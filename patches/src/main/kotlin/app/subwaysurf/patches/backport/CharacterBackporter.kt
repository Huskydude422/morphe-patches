package app.subwaysurf.patches.backport

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import java.io.File

/**
 * Copies characters (gamedata + Addressables content) from a newer build of the game into an older one.
 *
 * What a character is made of, in 3.42.2:
 *  - tower/gamedata/characters.json  characters.<id> = { id, priority, outfits[{ id, referenceId, unlockProduct, ... }] }
 *  - tower/gamedata/products.json    products.<unlockProduct> = price and items[{ id: "<id>.<outfit>", type: Character }]
 *  - aa/catalog.json                 addresses "<id>_<outfit>_outfit_config", "<id>_<outfit>_preview_big", ...
 *                                    loaded from bundles named characters|characterpreviews|characterposes-
 *                                    (builtin|remote)_assets_<id>_..., which in turn depend on shared bundles
 *                                    (monoscripts, shaders, common animations).
 *  - aa/Android/<name>.bundle          the built-in bundles; "remote" ones come from sybo:// (SYBO's CDN).
 */
internal class CharacterBackporter(
    private val target: ApkFiles,
    private val donor: ApkFiles,
    private val log: (String) -> Unit,
    /** Optional folder with already downloaded remote bundles (UnityCache "Shared" layout or flat files). */
    private val remoteBundles: File? = null,
    private val updateLocalization: Boolean = true,
    private val addNewOutfits: Boolean = false,
) {
    class Result(val characters: List<String>, val outfits: List<String>, val bundlesCopied: Int, val bundlesRemote: Int)

    private lateinit var tCat: AddressablesCatalog
    private lateinit var dCat: AddressablesCatalog
    private val imported = HashMap<Int, Int>()
    private val forcedBundles = HashSet<Int>()
    private var copied = 0
    private var remote = 0

    fun run(requested: List<String>): Result {
        val tGame = TowerGamedata(target)
        val dGame = TowerGamedata(donor)
        log("Target gamedata ${tGame.version}, donor gamedata ${dGame.version}")

        val tCharsFile = tGame.read("characters")
        val dCharsFile = dGame.read("characters")
        val tChars = tCharsFile.getAsJsonObject("characters")
        val dChars = dCharsFile.getAsJsonObject("characters")

        val wanted: List<String> = if (requested.isEmpty() || requested.any { it.equals("all", true) }) {
            dChars.keySet().filter { id -> !tChars.has(id) || (addNewOutfits && missingOutfits(tChars, dChars, id).isNotEmpty()) }
        } else {
            requested.map { name ->
                dChars.keySet().firstOrNull { it.equals(name, ignoreCase = true) }
                    ?: error("Character '$name' is not in the donor's characters.json")
            }
        }

        val newCharacters = mutableListOf<String>()
        val newOutfits = mutableListOf<String>() // "<id>.<outfit>"
        for (id in wanted) {
            if (!tChars.has(id)) {
                tChars.add(id, dChars.get(id).deepCopy())
                newCharacters += id
            } else if (addNewOutfits) {
                val missing = missingOutfits(tChars, dChars, id)
                val character = tChars.getAsJsonObject(id)
                val have = character.getAsJsonArray("outfits").map { it.asJsonObject }
                val add = missing.map { it.deepCopy() }
                // Keep the donor's outfit order; outfits only this version has stay after them.
                val donorOrder = dChars.getAsJsonObject(id).getAsJsonArray("outfits").map { it.asJsonObject.get("id").asString }
                val merged = (have + add).sortedBy { o -> donorOrder.indexOf(o.get("id").asString).let { if (it < 0) Int.MAX_VALUE else it } }
                character.add("outfits", JsonArray().apply { merged.forEach { add(it) } })
                add.forEach { newOutfits += "$id.${it.get("id").asString}" }
            } else {
                log("Skipping $id: already in this version")
            }
        }
        if (newCharacters.isEmpty() && newOutfits.isEmpty()) {
            log("Nothing to backport")
            return Result(emptyList(), emptyList(), 0, 0)
        }

        // Products that unlock the new characters/outfits.
        val tProductsFile = tGame.read("products")
        val dProducts = dGame.read("products").getAsJsonObject("products")
        val tProducts = tProductsFile.getAsJsonObject("products")
        val references = newCharacters.flatMap { id ->
            dChars.getAsJsonObject(id).getAsJsonArray("outfits").map { "$id.${it.asJsonObject.get("id").asString}" }
        } + newOutfits
        val productIds = LinkedHashSet<String>()
        for ((pid, product) in dProducts.entrySet()) {
            val items = product.asJsonObject.getAsJsonArray("items") ?: continue
            if (items.any { it.asJsonObject.get("id")?.asString in references }) productIds += pid
        }
        for (ref in references) {
            val (id, outfit) = ref.split('.', limit = 2)
            dChars.getAsJsonObject(id).getAsJsonArray("outfits").map { it.asJsonObject }
                .firstOrNull { it.get("id").asString == outfit }?.get("unlockProduct")?.asString?.let { productIds += it }
        }
        var addedProducts = 0
        for (pid in productIds) {
            val product = dProducts.get(pid)
            if (product == null) log("Warning: donor has no product '$pid'")
            else if (!tProducts.has(pid)) { tProducts.add(pid, product.deepCopy()); addedProducts++ }
        }
        log("Adding ${newCharacters.size} characters, ${newOutfits.size} outfits, $addedProducts products")

        // Addressables content.
        tCat = AddressablesCatalog(target.read(CATALOG) ?: error("$CATALOG not found"))
        dCat = AddressablesCatalog(donor.read(CATALOG) ?: error("The donor has no $CATALOG (catalog.bin donors are not supported)"))

        val charPrefixes = newCharacters.map { it.lowercase() + "_" }
        val outfitPrefixes = newOutfits.map { it.replace('.', '_').lowercase() + "_" }
        for (e in dCat.entries.indices) {
            if (!dCat.isBundle(e)) continue
            val name = dCat.fileName(e)
            val m = CHARACTER_BUNDLE.find(name) ?: continue
            val rest = m.groupValues[1]
            if (charPrefixes.any { rest.startsWith(it) } || outfitPrefixes.any { rest.startsWith(it) }) forcedBundles += e
        }
        log("Donor bundles for the selection: ${forcedBundles.size}")

        var assets = 0
        for (e in dCat.entries.indices) {
            if (dCat.isBundle(e)) continue
            if (dCat.dependencies(e).any { it in forcedBundles }) {
                importEntry(e, attachKeys = true)
                assets++
            }
        }
        // Bundles nothing points at still get their filename key so they can be found.
        forcedBundles.forEach { importEntry(it, attachKeys = true) }
        log("Imported $assets addressable assets")

        if (updateLocalization) replaceLocalization()

        // Write everything back.
        tGame.write("characters", tCharsFile)
        tGame.write("products", tProductsFile)
        tGame.save()
        target.write(CATALOG, tCat.toBytes())
        pinLocalCatalog()
        log("Copied $copied bundles into the APK, $remote left to download from SYBO's CDN")
        return Result(newCharacters, newOutfits, copied, remote)
    }

    private fun missingOutfits(t: JsonObject, d: JsonObject, id: String): List<JsonObject> {
        val have = t.getAsJsonObject(id)?.getAsJsonArray("outfits")?.map { it.asJsonObject.get("id").asString }?.toSet()
            ?: return emptyList()
        return d.getAsJsonObject(id).getAsJsonArray("outfits").map { it.asJsonObject }.filter { it.get("id").asString !in have }
    }

    /** Copies a donor entry (and, for assets, the bundles it depends on) into the target. Returns its target index. */
    private fun importEntry(e: Int, attachKeys: Boolean): Int {
        imported[e]?.let { return it }
        val result = if (dCat.isBundle(e)) importBundle(e) else importAsset(e)
        imported[e] = result
        if (attachKeys && !dCat.isBundle(e)) {
            for (k in dCat.keysOf(e)) {
                val tk = tCat.addKey(dCat.keys[k])
                if (result !in tCat.buckets[tk]) tCat.buckets[tk].add(result)
            }
        }
        return result
    }

    private fun importAsset(e: Int): Int {
        val src = dCat.entries[e]
        val deps = dCat.dependencies(e).map { importEntry(it, attachKeys = false) }
        val depKey = if (deps.isEmpty()) -1 else tCat.addDependencyKey(deps)
        val extra = dCat.extraRaw(e)?.let { tCat.addExtra(it) } ?: -1
        val primary = tCat.addKey(dCat.keys[src[5]])
        return tCat.addEntry(
            dCat.internalId(e), tCat.providerIndex(dCat.provider(e)), depKey, src[3], extra, primary,
            tCat.resourceTypeIndex(dCat.resourceType(e)),
        )
    }

    private fun importBundle(e: Int): Int {
        val options = dCat.bundleOptions(e)
        val bundleName = options?.get("m_BundleName")?.asString
        val file = dCat.fileName(e)
        tCat.bundleByFileName(file)?.let { return it }
        if (e !in forcedBundles && bundleName != null) {
            // A shared bundle (shaders, monoscripts, common animations). Two bundles with the same internal
            // name cannot be loaded at once, so the donor's assets must use the target's copy.
            tCat.bundleByName(bundleName)?.let { return it }
        }
        val src = dCat.entries[e]
        val donorId = dCat.internalId(e)
        val localPath = "assets/aa/Android/$file"
        val internalId: String = when {
            donorId.startsWith(AddressablesCatalog.RUNTIME_PATH) -> {
                val bytes = donor.read(localPath) ?: error("Donor bundle $localPath is missing")
                target.write(localPath, bytes); copied++
                "${AddressablesCatalog.RUNTIME_PATH}/Android/$file"
            }
            else -> {
                val cached = findCachedBundle(file, bundleName, options?.get("m_Hash")?.asString)
                if (cached != null) {
                    target.write(localPath, cached.readBytes()); copied++
                    "${AddressablesCatalog.RUNTIME_PATH}/Android/$file"
                } else {
                    remote++
                    donorId
                }
            }
        }
        val extra = dCat.extraRaw(e)?.let { tCat.addExtra(it) } ?: -1
        val primary = tCat.addKey(AddressablesCatalog.Key.ascii(file))
        val idx = tCat.addEntry(
            internalId, tCat.providerIndex(dCat.provider(e)), -1, src[3], extra, primary,
            tCat.resourceTypeIndex(dCat.resourceType(e)),
        )
        tCat.buckets[primary].add(idx)
        return idx
    }

    private fun findCachedBundle(file: String, bundleName: String?, hash: String?): File? {
        val dir = remoteBundles ?: return null
        val candidates = buildList {
            add(File(dir, file))
            if (bundleName != null && hash != null) {
                add(File(dir, "$bundleName/$hash/__data"))
                add(File(dir, "Shared/$bundleName/$hash/__data"))
            }
        }
        return candidates.firstOrNull { it.isFile }
    }

    /** Points the target's localization_strings_* addresses at the donor's tables, so new names resolve. */
    private fun replaceLocalization() {
        var replaced = 0
        for (k in dCat.keys.indices) {
            val text = dCat.keys[k].text ?: continue
            if (!text.startsWith("localization_strings_")) continue
            val tk = tCat.keyOf(text) ?: continue
            val donorEntries = dCat.buckets[k].filter { !dCat.isBundle(it) }
            if (donorEntries.isEmpty()) continue
            donorEntries.flatMap { dCat.dependencies(it) }
                .filter { dCat.fileName(it).startsWith("sybo.localization-") }.forEach { forcedBundles += it }
            val newEntries = donorEntries.map { importEntry(it, attachKeys = false) }
            tCat.buckets[tk].clear()
            tCat.buckets[tk].addAll(newEntries)
            replaced++
        }
        log("Localization tables taken from the donor: $replaced")
    }

    /**
     * The main catalog location depends on the remote catalog hash, so Addressables would replace this
     * catalog with SYBO's remote one whenever that hash changes. Dropping the dependency keeps the
     * patched catalog in use. Remote bundles (sybo://...) still download as before.
     */
    private fun pinLocalCatalog() {
        val bytes = target.read(SETTINGS) ?: return
        val settings = com.google.gson.JsonParser.parseString(bytes.decodeToString()).asJsonObject
        var changed = false
        for (loc in settings.getAsJsonArray("m_CatalogLocations")) {
            val o = loc.asJsonObject
            if (o.getAsJsonArray("m_Keys")?.any { it.asString == "AddressablesMainContentCatalog" } == true &&
                (o.getAsJsonArray("m_Dependencies")?.size() ?: 0) > 0
            ) {
                o.add("m_Dependencies", JsonArray())
                changed = true
            }
        }
        if (changed) target.write(SETTINGS, com.google.gson.GsonBuilder().serializeNulls().disableHtmlEscaping().create().toJson(settings).encodeToByteArray())
    }

    companion object {
        const val CATALOG = "assets/aa/catalog.json"
        const val SETTINGS = "assets/aa/settings.json"
        private val CHARACTER_BUNDLE = Regex("^(?:characters|characterpreviews|characterposes)-(?:builtin|remote)_assets_(.+)$")
    }
}
