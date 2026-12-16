package app.subwaysurf.patches.backport

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonParser
import java.io.File

/**
 * Copies Addressables content (catalog entries and their bundles) from a donor build's catalog into the target's.
 * Shared by the character backport and the board / profile item backport.
 *
 * A selection is a set of donor bundles ("forced" bundles). Every donor asset that depends on one of them is
 * imported with all of its addresses, together with the bundles it depends on:
 *  - forced bundles are always copied (built-in) or kept as remote URLs;
 *  - other (shared) bundles are mapped to the target's bundle with the same internal name when it has one,
 *    because Unity can't load two bundles with the same internal name at once.
 */
internal class AddressablesImporter(
    private val target: ApkFiles,
    private val donor: ApkFiles,
    private val log: (String) -> Unit,
    /** Optional folder with already downloaded remote bundles (UnityCache "Shared" layout or flat files). */
    private val remoteBundles: File? = null,
) {
    val tCat = AddressablesCatalog(target.read(CATALOG) ?: error("$CATALOG not found"))
    val dCat = AddressablesCatalog(
        donor.read(CATALOG) ?: error("The donor has no $CATALOG (catalog.bin donors are not supported)"),
    )
    private val originalEntryCount = tCat.entries.size
    private val imported = HashMap<Int, Int>()
    private val forcedBundles = HashSet<Int>()

    var copied = 0
        private set
    var remote = 0
        private set

    /** Donor bundle entries with their file names, and donor asset entries by the bundles they depend on. */
    private val donorBundles = ArrayList<Pair<Int, String>>()
    private val dependents = HashMap<Int, MutableList<Int>>()

    init {
        for (e in dCat.entries.indices) {
            if (dCat.isBundle(e)) donorBundles += e to dCat.fileName(e)
            else dCat.dependencies(e).forEach { dependents.getOrPut(it) { mutableListOf() } += e }
        }
    }

    /** Donor bundles whose file name matches. */
    fun bundlesWhere(predicate: (String) -> Boolean): Set<Int> =
        donorBundles.filter { (_, name) -> predicate(name) }.mapTo(HashSet()) { it.first }

    /** File names of built-in bundles the selection needs that are neither in the donor nor in the target. */
    fun missingFor(forced: Set<Int>): Set<String> {
        val needed = HashSet<Int>(forced)
        for (b in forced) dependents[b]?.forEach { a -> needed += dCat.dependencies(a) }
        return needed.filter { b -> needsImport(b, b in forced) && !bundleAvailable(b) }.mapTo(LinkedHashSet()) { dCat.fileName(it) }
    }

    /**
     * Imports everything that depends on [forced]. Assets that depend on one of [replacing] take over their
     * addresses from this version's entries (used when this version's copy of a bundle is replaced by the donor's).
     * Returns the number of assets imported.
     */
    fun import(forced: Set<Int>, replacing: Set<Int> = emptySet()): Int {
        forcedBundles += forced
        val assets = forced.flatMap { dependents[it].orEmpty() }.toSortedSet()
        assets.forEach { a -> importEntry(a, attachKeys = true, replace = dCat.dependencies(a).any { it in replacing }) }
        // Bundles nothing points at still get their filename key so they can be found.
        forced.forEach { importEntry(it, attachKeys = true) }
        return assets.size
    }

    /**
     * Replaces a shared built-in bundle (one the donor and target share by internal name, such as
     * common-builtin_assets_shaders_common, given by its file-name prefix) with the donor's newer copy, in place.
     *
     * Needed for backported stages whose materials use a shader the older build never shipped: the sky
     * of 3.72+ stages uses SYBO/SkyboxGradient, which 3.42.2 has no copy of, so that material renders
     * magenta. The donor's shader bundle is a strict superset of the target's — every shader the
     * target already had keeps the same path id and name — so swapping in the donor's copy adds the
     * missing shaders without disturbing anything the target already resolved. The catalog entry is
     * kept (every dependent keeps pointing at it); only its on-disk bytes and request options (CRC,
     * size) become the donor's, so the CRC still matches the bytes on disk.
     *
     * A no-op when the two builds ship the same bundle, when the target's copy is not built in, or
     * when the donor has no built-in copy. Returns true when it replaced the bundle.
     */
    fun upgradeSharedBundle(fileNamePrefix: String): Boolean {
        // m_BundleName is a hashed internal name (d35048f7... for the shader bundle), so find the
        // donor's bundle by its file name and match the target's copy by that internal name.
        val de = donorBundles.firstOrNull { (_, name) -> name.startsWith("${fileNamePrefix}_") }?.first ?: run {
            log("Not upgrading $fileNamePrefix: the donor has no such bundle")
            return false
        }
        val bundleName = dCat.bundleOptions(de)?.get("m_BundleName")?.asString ?: run {
            log("Not upgrading $fileNamePrefix: the donor's copy has no bundle name")
            return false
        }
        val te = tCat.bundleByName(bundleName) ?: run {
            log("Not upgrading $fileNamePrefix: this version has no bundle named $bundleName")
            return false
        }
        if (tCat.bundleOptions(te)?.get("m_Hash")?.asString == dCat.bundleOptions(de)?.get("m_Hash")?.asString) {
            log("Not upgrading $fileNamePrefix: both versions ship the same copy")
            return false
        }
        val targetId = tCat.internalId(te)
        if (!targetId.startsWith(AddressablesCatalog.RUNTIME_PATH)) {
            log("Not upgrading $fileNamePrefix: the target's copy is not a built-in bundle")
            return false
        }
        val source = locateBuiltin(de) ?: run {
            log("Not upgrading $fileNamePrefix: the donor has no built-in copy")
            return false
        }
        val bytes = if (source.startsWith(CACHED)) File(source.removePrefix(CACHED)).readBytes()
        else donor.read(source) ?: return false
        val relative = targetId.removePrefix(AddressablesCatalog.RUNTIME_PATH).trimStart('/')
        target.write("assets/aa/$relative", bytes); copied++
        dCat.extraRaw(de)?.let { tCat.entries[te][4] = tCat.addExtra(it) }
        log("Upgraded shared bundle $fileNamePrefix to the donor's (${bytes.size} bytes)")
        return true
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

    /**
     * Points the target's localization_strings_* addresses at the donor's tables, so new names resolve.
     * Languages already pointing at the donor's tables (an earlier patch did it) are left alone.
     */
    fun replaceLocalization() {
        var replaced = 0
        var already = 0
        for (k in dCat.keys.indices) {
            val text = dCat.keys[k].text ?: continue
            if (!text.startsWith("localization_strings_")) continue
            val tk = tCat.keyOf(text) ?: continue
            val donorEntries = dCat.buckets[k].filter { !dCat.isBundle(it) }
            if (donorEntries.isEmpty()) continue
            val own = donorEntries.flatMap { dCat.dependencies(it) }.filter { dCat.fileName(it).startsWith("sybo.localization-") }
            val ownFiles = own.map { dCat.fileName(it) }.toSet()
            val current = tCat.buckets[tk].flatMap { tCat.dependencies(it) }.map { tCat.fileName(it) }.toSet()
            if (ownFiles.isNotEmpty() && current.containsAll(ownFiles)) { already++; continue }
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
        log("Localization tables taken from the donor: $replaced" + if (already > 0) " ($already already were)" else "")
    }

    /** Writes the catalog and keeps the game on it (see [pinLocalCatalog]). */
    fun save() {
        target.write(CATALOG, tCat.toBytes())
        pinLocalCatalog()
    }

    private fun pinLocalCatalog() = pinLocalCatalog(target)

    companion object {
        const val CATALOG = "assets/aa/catalog.json"
        const val SETTINGS = "assets/aa/settings.json"
        private const val CACHED = "file:"
    }
}

/**
 * The main catalog location depends on the remote catalog hash, so Addressables would replace the patched
 * catalog with SYBO's remote one whenever that hash changes. Dropping the dependency keeps the patched catalog
 * in use. Remote bundles (sybo://...) still download as before.
 */
internal fun pinLocalCatalog(target: ApkFiles) {
    val bytes = target.read(AddressablesImporter.SETTINGS) ?: return
    val settings = JsonParser.parseString(bytes.decodeToString()).asJsonObject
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
    if (changed) target.write(
        AddressablesImporter.SETTINGS,
        GsonBuilder().serializeNulls().disableHtmlEscaping().create().toJson(settings).encodeToByteArray(),
    )
}
