package app.subwaysurf.patches.backport

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import java.io.File

/**
 * Copies stages (cities: the track, buildings and props you run through) and boombox songs from a newer build
 * of the game into an older one, the same way [CharacterBackporter] copies characters.
 *
 * Stages, in 3.42.2:
 *  - tower/gamedata/cities.json   cities.<id> = { id, addressablesKey "<id>_config", musicKey, name? }
 *  - aa/catalog.json              "<id>_config" loaded from themes-(builtin|remote)_assets_<id>_config, which
 *                                 depends on the shared theme bundles; city icon icon_city_<id>_01 in cityicons-...
 * Songs:
 *  - tower/gamedata/general.json  availableMusic[{ active, key "music_<x>", name }] (the boombox list; 3.72.0
 *                                 keeps the same list in music.json)
 *  - aa/catalog.json              "music_<x>" loaded from music-(builtin|remote)_assets_music_<x>
 *
 * Most stages and songs are remote in both versions: their entries point at SYBO's CDN and download on first use.
 */
internal class StageBackporter(
    private val target: ApkFiles,
    private val donor: ApkFiles,
    private val log: (String) -> Unit,
    private val remoteBundles: File? = null,
    private val updateLocalization: Boolean = true,
) {
    class Result(val stages: List<String>, val replaced: List<String>, val songs: List<String>, val skipped: List<String>)

    private val skipped = mutableListOf<String>()
    private lateinit var importer: AddressablesImporter

    /**
     * [stages]: city ids, "all" or "none". [builtinOverRemote]: also take the donor's built-in copy of stages this
     * version only has as a download. [songs]: also add the donor's boombox songs this version does not have.
     */
    fun run(stages: List<String>, builtinOverRemote: Boolean, songs: Boolean): Result {
        val tGame = TowerGamedata(target)
        val dGame = TowerGamedata(donor)
        log("Target gamedata ${tGame.version}, donor gamedata ${dGame.version}")
        importer = AddressablesImporter(target, donor, log, remoteBundles)
        val t = importer.tCat
        val d = importer.dCat

        val forced = HashSet<Int>()
        val replacing = HashSet<Int>()
        val musicKeys = LinkedHashSet<String>()

        // ---- stages ----
        val tCitiesFile = tGame.read("cities")
        val tCities = tCitiesFile.getAsJsonObject("cities")
        val dCities = dGame.read("cities").getAsJsonObject("cities")
        val newStages = mutableListOf<String>()
        val replacedStages = mutableListOf<String>()
        if (stages.none { it.equals("none", true) }) {
            val all = stages.isEmpty() || stages.any { it.equals("all", true) }
            val wanted = if (all) dCities.keySet().toList() else stages.map { name ->
                dCities.keySet().firstOrNull { it.equals(name, true) } ?: error("Stage '$name' is not in the donor's cities.json")
            }
            val done = HashSet<String>() // addressables keys already handled (some cities share one theme)
            for (id in wanted) {
                val city = dCities.getAsJsonObject(id)
                val key = city.get("addressablesKey")?.asString ?: "${id}_config"
                val themes = themeBundles(key)
                if (themes.isEmpty()) { if (!all) log("Skipping stage $id: the donor has no theme for $key"); continue }
                val inTarget = t.keyOf(key) != null
                val replace = inTarget && builtinOverRemote && !targetHasBuiltin(key) && themes.any { d.isBuiltin(it) }
                if (key !in done) {
                    if (inTarget && !replace) {
                        if (!all) log("Skipping stage $id: already in this version")
                        if (!tCities.has(id)) tCities.add(id, city.deepCopy())
                        continue
                    }
                    val bundles = themes + iconBundles(id)
                    val missing = importer.missingFor(bundles)
                    if (missing.isNotEmpty()) { skip("stage $id", missing); continue }
                    forced += bundles
                    if (replace) { replacing += themes; replacedStages += id }
                    done += key
                }
                if (!tCities.has(id)) {
                    tCities.add(id, city.deepCopy())
                    if (!replace) newStages += id
                }
                city.get("musicKey")?.asString?.let { musicKeys += it }
            }
        }

        // ---- songs ----
        val tGeneralFile = tGame.read("general")
        val available = tGeneralFile.getAsJsonArray("availableMusic") ?: JsonArray().also { tGeneralFile.add("availableMusic", it) }
        val listed = available.mapNotNull { it.asJsonObject.get("key")?.asString }.toHashSet()
        val newSongs = mutableListOf<Pair<String, String>>() // key to name
        if (songs) {
            val music = if (dGame.has("music")) dGame.read("music").getAsJsonObject("entries") else null
            val dGeneral = dGame.read("general").getAsJsonArray("availableMusic")
            val donorSongs: List<Pair<String, String?>> = music?.entrySet()?.map { (k, v) -> k to v.asJsonObject.get("name")?.asString }
                ?: dGeneral?.mapNotNull { e -> e.asJsonObject.get("key")?.asString?.let { it to e.asJsonObject.get("name")?.asString } }
                ?: emptyList()
            for ((key, name) in donorSongs) {
                if (key == "default" || key in listed) continue
                if (t.keyOf(key) == null) {
                    val bundles = musicBundles(key)
                    if (bundles.isEmpty()) continue
                    val missing = importer.missingFor(bundles)
                    if (missing.isNotEmpty()) { skip("song $key", missing); continue }
                    forced += bundles
                }
                newSongs += key to (name ?: key)
                listed += key
            }
        }
        // Stage themes play their own song, so bring those along even without the boombox songs.
        for (key in musicKeys) {
            if (t.keyOf(key) != null) continue
            val bundles = musicBundles(key)
            if (bundles.isEmpty() || importer.missingFor(bundles).isNotEmpty()) continue
            forced += bundles
        }

        log("Donor bundles for the selection: ${forced.size} (${replacing.size} replacing this version's)")
        log("Imported ${importer.import(forced, replacing)} addressable assets")
        // Backported stages (3.72+) use shaders the 3.42.2 shader bundle never shipped — most
        // visibly SYBO/SkyboxGradient for the sky, which renders magenta when missing. Bring the
        // donor's shader bundle (a superset, same path ids) over so those shaders resolve.
        if (newStages.isNotEmpty() || replacedStages.isNotEmpty()) {
            importer.upgradeSharedBundle("common-builtin_assets_shaders_common")
        }
        if (updateLocalization) importer.replaceLocalization()

        if (newSongs.isNotEmpty()) {
            // Newest first, right after the "default" entry, like the game's own list.
            val entries = available.map { it }
            val insertAt = entries.indexOfFirst { it.asJsonObject.get("key") == null }.let { if (it < 0) 0 else it + 1 }
            val rebuilt = JsonArray()
            entries.take(insertAt).forEach { rebuilt.add(it) }
            newSongs.forEach { (key, name) ->
                rebuilt.add(JsonObject().apply { addProperty("active", true); addProperty("key", key); addProperty("name", name) })
            }
            entries.drop(insertAt).forEach { rebuilt.add(it) }
            tGeneralFile.add("availableMusic", rebuilt)
            tGame.write("general", tGeneralFile)
        }
        tGame.write("cities", tCitiesFile)
        tGame.save()
        importer.save()
        log("Copied ${importer.copied} bundles into the APK, ${importer.remote} left to download from SYBO's CDN")
        return Result(newStages, replacedStages, newSongs.map { it.first }, skipped)
    }

    private fun skip(what: String, missing: Collection<String>) {
        skipped += what
        log("Skipping $what: the donor lacks ${missing.size} built-in bundle(s), e.g. ${missing.first()}")
    }

    private fun AddressablesCatalog.isBuiltin(e: Int) = internalId(e).startsWith(AddressablesCatalog.RUNTIME_PATH)

    /** The donor's theme bundles of an addressables key (themes-..._<id>_config). */
    private fun themeBundles(key: String): Set<Int> {
        val d = importer.dCat
        val k = d.keyOf(key) ?: return emptySet()
        return d.buckets[k].filter { !d.isBundle(it) }.flatMap { d.dependencies(it) }
            .filter { d.fileName(it).startsWith("themes-") }.toSet()
    }

    private fun targetHasBuiltin(key: String): Boolean {
        val t = importer.tCat
        val k = t.keyOf(key) ?: return false
        return t.buckets[k].filter { !t.isBundle(it) }.flatMap { t.dependencies(it) }
            .any { t.fileName(it).startsWith("themes-") && t.isBuiltin(it) }
    }

    private fun iconBundles(id: String): Set<Int> {
        val re = Regex("^cityicons-(?:builtin|remote)_assets_icon_city_${Regex.escape(id.lowercase())}_\\d+_[0-9a-f]{32}\\.bundle$")
        return importer.bundlesWhere { re.matches(it) }
    }

    private fun musicBundles(key: String): Set<Int> {
        val re = Regex("^music-(?:builtin|remote)_assets_${Regex.escape(key.lowercase())}_[0-9a-f]{32}\\.bundle$")
        return importer.bundlesWhere { re.matches(it) }
    }
}
