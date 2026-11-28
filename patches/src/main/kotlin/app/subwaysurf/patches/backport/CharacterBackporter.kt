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
    /** List new characters in the character screen (the shop's "characters" group), like the core crew. */
    private val showInCharacterScreen: Boolean = true,
) {
    class Result(
        val characters: List<String>,
        val outfits: List<String>,
        val bundlesCopied: Int,
        val bundlesRemote: Int,
        val skipped: List<String> = emptyList(),
    )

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

        tCat = AddressablesCatalog(target.read(CATALOG) ?: error("$CATALOG not found"))
        originalEntryCount = tCat.entries.size
        dCat = AddressablesCatalog(donor.read(CATALOG) ?: error("The donor has no $CATALOG (catalog.bin donors are not supported)"))
        indexDonor()

        // Decide what to add before changing anything, so a character with missing bundles is skipped whole.
        val newCharacters = mutableListOf<String>()
        val newOutfits = mutableListOf<String>() // "<id>.<outfit>"
        val outfitAdds = LinkedHashMap<String, List<JsonObject>>()
        for (id in wanted) {
            if (!tChars.has(id)) {
                val missing = missingBundlesFor(listOf(id.lowercase() + "_"))
                if (missing.isNotEmpty()) { skip(id, missing); continue }
                newCharacters += id
            } else if (addNewOutfits) {
                val add = missingOutfits(tChars, dChars, id)
                if (add.isEmpty()) continue
                // New outfits live in the donor's <id>_common bundle, which can't be loaded next to this
                // version's copy (same internal name), so the whole character switches to the donor's bundles.
                val missing = missingBundlesFor(listOf(id.lowercase() + "_"))
                if (missing.isNotEmpty()) { skip("$id outfits", missing); continue }
                run {
                    outfitAdds[id] = add
                    add.forEach { newOutfits += "$id.${it.get("id").asString}" }
                }
            } else {
                log("Skipping $id: already in this version")
            }
        }
        if (skipped.isNotEmpty()) log("Skipped ${skipped.size} (bundles missing from the donor): ${skipped.joinToString()}")
        if (newCharacters.isEmpty() && newOutfits.isEmpty()) {
            log("Nothing to backport")
            return Result(emptyList(), emptyList(), 0, 0, skipped)
        }

        for (id in newCharacters) tChars.add(id, dChars.get(id).deepCopy())
        for ((id, add) in outfitAdds) {
            val character = tChars.getAsJsonObject(id)
            val have = character.getAsJsonArray("outfits").map { it.asJsonObject }
            // Keep the donor's outfit order; outfits only this version has stay after them.
            val donorOrder = dChars.getAsJsonObject(id).getAsJsonArray("outfits").map { it.asJsonObject.get("id").asString }
            val merged = (have + add.map { it.deepCopy() })
                .sortedBy { o -> donorOrder.indexOf(o.get("id").asString).let { if (it < 0) Int.MAX_VALUE else it } }
            character.add("outfits", JsonArray().apply { merged.forEach { add(it) } })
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

        // 3.42.2 lists only the shop's "characters" group, owned characters and whatever an event puts on sale,
        // so without this the new characters exist but never show up.
        var listed = 0
        val tShopFile = if (showInCharacterScreen) tGame.read("shop") else null
        tShopFile?.getAsJsonArray("groups")?.map { it.asJsonObject }?.firstOrNull { it.get("id")?.asString == "characters" }
            ?.getAsJsonArray("products")?.let { group ->
                val present = group.map { it.asString }.toMutableSet()
                for (id in newCharacters) {
                    val outfits = dChars.getAsJsonObject(id).getAsJsonArray("outfits").map { it.asJsonObject }
                    val product = (outfits.firstOrNull { it.get("id").asString == "default" } ?: outfits.firstOrNull())
                        ?.get("unlockProduct")?.asString ?: continue
                    if (tProducts.has(product) && present.add(product)) { group.add(product); listed++ }
                }
            }
        if (tShopFile != null) log("Listed $listed new characters in the character screen")

        // Addressables content.
        val replacedPrefixes = outfitAdds.keys.map { it.lowercase() + "_" }
        val prefixes = newCharacters.map { it.lowercase() + "_" } + replacedPrefixes
        forcedBundles += bundlesFor(prefixes)
        val replacedBundles = bundlesFor(replacedPrefixes)
        log("Donor bundles for the selection: ${forcedBundles.size} (${replacedBundles.size} replacing this version's)")

        val assets = forcedBundles.flatMap { dependents[it].orEmpty() }.toSortedSet()
        assets.forEach { a ->
            importEntry(a, attachKeys = true, replace = dCat.dependencies(a).any { it in replacedBundles })
        }
        // Bundles nothing points at still get their filename key so they can be found.
        forcedBundles.toList().forEach { importEntry(it, attachKeys = true) }
        log("Imported ${assets.size} addressable assets")

        if (updateLocalization) replaceLocalization()

        // Write everything back.
        tGame.write("characters", tCharsFile)
        tGame.write("products", tProductsFile)
        if (tShopFile != null) tGame.write("shop", tShopFile)
        tGame.save()
        target.write(CATALOG, tCat.toBytes())
        pinLocalCatalog()
        log("Copied $copied bundles into the APK, $remote left to download from SYBO's CDN")
        return Result(newCharacters, newOutfits, copied, remote, skipped)
    }

    private val skipped = mutableListOf<String>()
    private fun skip(what: String, missing: Collection<String>) {
        skipped += what
        log("Skipping $what: the donor lacks ${missing.size} built-in bundle(s), e.g. ${missing.first()}")
    }

    /** Donor character bundles, by the part of their name after "_assets_", and asset entries by bundle. */
    private val characterBundles = ArrayList<Pair<Int, String>>()
    private val dependents = HashMap<Int, MutableList<Int>>()

    private fun indexDonor() {
        for (e in dCat.entries.indices) {
            if (dCat.isBundle(e)) {
                CHARACTER_BUNDLE.find(dCat.fileName(e))?.let { characterBundles += e to it.groupValues[1] }
            } else {
                dCat.dependencies(e).forEach { dependents.getOrPut(it) { mutableListOf() } += e }
            }
        }
    }

    private fun bundlesFor(prefixes: List<String>): Set<Int> =
        characterBundles.filter { (_, rest) -> prefixes.any { rest.startsWith(it) } }.mapTo(HashSet()) { it.first }

    /** Built-in donor bundles the selection would need that can be found neither in the donor nor in the target. */
    private fun missingBundlesFor(prefixes: List<String>): Set<String> {
        val forced = bundlesFor(prefixes)
        val needed = HashSet<Int>(forced)
        for (b in forced) dependents[b]?.forEach { a -> needed += dCat.dependencies(a) }
        return needed.filter { b -> needsImport(b, b in forced) && !bundleAvailable(b) }.mapTo(LinkedHashSet()) { dCat.fileName(it) }
    }

    /** Whether a donor bundle has to be copied (false when the target already has it or an equivalent shared one). */
    private fun needsImport(e: Int, forced: Boolean): Boolean {
        if (tCat.bundleByFileName(dCat.fileName(e)) != null) return false
        if (!forced) dCat.bundleOptions(e)?.get("m_BundleName")?.asString?.let { if (tCat.bundleByName(it) != null) return false }
        return true
    }

    private fun bundleAvailable(e: Int): Boolean {
        val id = dCat.internalId(e)
        if (!id.startsWith(AddressablesCatalog.RUNTIME_PATH)) return true // remote: downloads at runtime
        return locateBuiltin(e) != null
    }

    /** The donor path of a built-in bundle: its path under the runtime folder, else any donor file of that name. */
    private fun locateBuiltin(e: Int): String? {
        val relative = dCat.internalId(e).removePrefix(AddressablesCatalog.RUNTIME_PATH).trimStart('/')
        val direct = "assets/aa/$relative"
        if (donor.exists(direct)) return direct
        val options = dCat.bundleOptions(e)
        findCachedBundle(dCat.fileName(e), options?.get("m_BundleName")?.asString, options?.get("m_Hash")?.asString)
            ?.let { return CACHED + it.path }
        return donor.findByName(dCat.fileName(e))
    }

    private fun missingOutfits(t: JsonObject, d: JsonObject, id: String): List<JsonObject> {
        val have = t.getAsJsonObject(id)?.getAsJsonArray("outfits")?.map { it.asJsonObject.get("id").asString }?.toSet()
            ?: return emptyList()
        return d.getAsJsonObject(id).getAsJsonArray("outfits").map { it.asJsonObject }.filter { it.get("id").asString !in have }
    }

    /** Copies a donor entry (and, for assets, the bundles it depends on) into the target. Returns its target index. */
    /**
     * Copies a donor entry (and, for assets, the bundles it depends on) into the target. Returns its target index.
     * With [replace], the asset's addresses stop pointing at this version's entries and point at the donor's.
     */
    private fun importEntry(e: Int, attachKeys: Boolean, replace: Boolean = false): Int {
        imported[e]?.let { return it }
        val result = if (dCat.isBundle(e)) importBundle(e) else importAsset(e)
        imported[e] = result
        if (attachKeys && !dCat.isBundle(e)) {
            for (k in dCat.keysOf(e)) {
                val tk = tCat.addKey(dCat.keys[k])
                if (replace) tCat.buckets[tk].removeAll { it < originalEntryCount }
                if (result !in tCat.buckets[tk]) tCat.buckets[tk].add(result)
            }
        }
        return result
    }

    private var originalEntryCount = 0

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
                val source = locateBuiltin(e) ?: error("Donor bundle $file is missing")
                val bytes = if (source.startsWith(CACHED)) File(source.removePrefix(CACHED)).readBytes()
                else donor.read(source) ?: error("Donor bundle $source is missing")
                // Keep the bundle's place under the runtime folder (3.72.0 uses Android/<version>/...).
                val relative = donorId.removePrefix(AddressablesCatalog.RUNTIME_PATH).trimStart('/')
                target.write("assets/aa/$relative", bytes); copied++
                donorId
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
            val own = donorEntries.flatMap { dCat.dependencies(it) }.filter { dCat.fileName(it).startsWith("sybo.localization-") }
            val deps = donorEntries.flatMap { dCat.dependencies(it) }
            if (deps.any { needsImport(it, it in own) && !bundleAvailable(it) }) {
                log("Keeping this version's $text: the donor's bundle is missing")
                continue
            }
            forcedBundles += own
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
        private const val CACHED = "file:"
        private val CHARACTER_BUNDLE = Regex("^(?:characters|characterpreviews|characterposes)-(?:builtin|remote)_assets_(.+)$")
    }
}
