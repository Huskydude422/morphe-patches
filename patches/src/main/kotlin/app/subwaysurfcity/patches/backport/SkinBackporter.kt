package app.subwaysurfcity.patches.backport

import app.subwaysurf.patches.backport.AddressablesCatalog
import app.subwaysurf.patches.backport.AddressablesImporter
import app.subwaysurf.patches.backport.ApkFiles
import app.subwaysurf.patches.backport.TowerGamedata
import com.google.gson.GsonBuilder
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Copies surfer skins from a newer Subway Surfers City build (same Unity version) into 2.2.1.
 *
 * What a skin is made of:
 *  - tower/gamedata/surferskins.json   skins[{ dataTag, localizationKey, available, unlockType, rarity }]
 *  - the built-in config bundle (sybo.subway2.config-builtin_assets_all_*.bundle):
 *      SurferSkinConfig_*       { _id (= dataTag), _surferId, _skinCharacterConfig, _skinRenderSprite, ... }
 *      CharacterDataConfig_*    the skin's meshes, materials and animator (AssetReferences)
 *      RemoteSurferSkinConfigCollection._configs   the list the game reads every skin from
 *  - Addressables entries for those AssetReferences, in per-skin bundles that download from SYBO's CDN.
 *
 * The donor's config bundle can't simply replace this version's (its trials and campaign configs are of a
 * different game version), so the new SurferSkinConfig / CharacterDataConfig objects are copied into this
 * version's config bundle and appended to the collection.
 */
internal class SkinBackporter(
    private val target: ApkFiles,
    private val donor: ApkFiles,
    private val log: (String) -> Unit,
    private val remoteBundles: File? = null,
    private val updateLocalization: Boolean = true,
    /** Also take skins whose assets live in a surfer's main bundle, switching that surfer to the donor's bundle. */
    private val replaceSurferBundles: Boolean = false,
) {
    class Result(val skins: List<String>, val skipped: List<String>, val bundlesCopied: Int, val bundlesRemote: Int)

    fun run(requested: List<String>): Result {
        val importer = AddressablesImporter(target, donor, log, remoteBundles)
        val tCat = importer.tCat
        val dCat = importer.dCat

        val tEntry = configBundle(tCat) ?: error("This version's config bundle is not in its catalog")
        val dEntry = configBundle(dCat) ?: error("The donor's config bundle is not in its catalog")
        val tPath = bundlePath(tCat, tEntry)
        val tBundle = UnityBundle(target.read(tPath) ?: error("$tPath not found"))
        val dBundle = UnityBundle(donor.read(bundlePath(dCat, dEntry)) ?: donor.findByName(dCat.fileName(dEntry))?.let { donor.read(it) }
            ?: error("The donor's config bundle ${dCat.fileName(dEntry)} is missing"))
        val tNode = tBundle.node { it.flags and 4 != 0 }
        val dNode = dBundle.node { it.flags and 4 != 0 }
        require(tNode.name == dNode.name) { "The config bundles differ (${tNode.name} / ${dNode.name})" }
        val t = SerializedFile(tNode.data)
        val d = SerializedFile(dNode.data)

        val tNames = HashMap<String, SerializedFile.Obj>()
        for (o in t.objects) if (t.types[o.typeIndex].classId == 114) (t.read(o)["m_Name"] as? String)?.let { tNames[it] = o }
        val collection = tNames[COLLECTION] ?: error("$COLLECTION not found in this version's config bundle")
        val collectionValue = t.read(collection)
        val tConfigs = (collectionValue["_configs"] as List<*>).map { it as SerializedFile.PPtr }
        val firstConfig = t.obj(tConfigs.first().pathId) ?: error("Skin config ${tConfigs.first().pathId} missing")
        val skinScript = t.read(firstConfig)["m_Script"] as SerializedFile.PPtr
        val skinType = firstConfig.typeIndex
        val skinTree = t.tree(firstConfig)

        // Donor skin configs this version has neither by object id nor by name.
        val candidates = d.objects.filter { o ->
            if (d.types[o.typeIndex].classId != 114 || t.obj(o.pathId) != null) return@filter false
            val v = d.read(o)
            val script = v["m_Script"] as? SerializedFile.PPtr ?: return@filter false
            script.pathId == skinScript.pathId && sameExternal(d, t, script.fileId) && (v["m_Name"] as String) !in tNames
        }
        val wantAll = requested.isEmpty() || requested.any { it.equals("all", true) }

        val tGame = TowerGamedata(target)
        val dGame = TowerGamedata(donor)
        val tSkinsFile = tGame.read("surferskins")
        val tSkins = tSkinsFile.getAsJsonArray("skins")
        val dSkins = dGame.read("surferskins").getAsJsonArray("skins").associateBy { it.asJsonObject.get("dataTag").asInt }
        val haveTags = tSkins.map { it.asJsonObject.get("dataTag").asInt }.toSet()

        val forced = HashSet<Int>()
        val replacing = HashSet<Int>()
        val chosen = ArrayList<Pair<SerializedFile.Obj, SerializedFile.Obj?>>() // skin config, its new character config
        val names = ArrayList<String>()
        val skipped = ArrayList<String>()
        for (o in candidates) {
            val v = d.read(o)
            val name = v["m_Name"] as String
            val short = name.removePrefix("SurferSkinConfig_")
            if (!wantAll && requested.none { short.equals(it, true) || name.equals(it, true) }) continue
            val tag = ((v["_id"] as Map<*, *>)["_id"]) as Int
            val gamedata = dSkins[tag]
            if (gamedata == null) { skipped += "$short (not in the donor's surferskins.json)"; continue }
            if (tag in haveTags) { skipped += "$short (already in this version's gamedata)"; continue }

            val charRef = v["_skinCharacterConfig"] as SerializedFile.PPtr
            val charObj = if (charRef.fileId == 0 && t.obj(charRef.pathId) == null) d.obj(charRef.pathId) else null
            val refs = LinkedHashSet<String>()
            collectRefs(v, refs)
            charObj?.let { collectRefs(d.read(it), refs) }
            if (!pointersResolve(d, t, listOfNotNull(o, charObj), candidates)) { skipped += "$short (references objects this version lacks)"; continue }

            val skinForced = HashSet<Int>()
            val skinReplacing = HashSet<Int>()
            var reason: String? = null
            for (guid in refs) {
                if (tCat.keyOf(guid) != null) continue
                val k = dCat.keyOf(guid)
                val asset = k?.let { dCat.buckets[it].firstOrNull { e -> !dCat.isBundle(e) } }
                if (asset == null) { reason = "asset $guid missing from the donor"; break }
                val own = dCat.dependencies(asset).firstOrNull() ?: continue
                val ownName = dCat.bundleOptions(own)?.get("m_BundleName")?.asString
                if (ownName != null && tCat.bundleByName(ownName) != null) {
                    val file = dCat.fileName(own)
                    if (replaceSurferBundles && file.startsWith("sybo.subway2.art.surfers.")) skinReplacing += own
                    else { reason = "needs the donor's ${file.substringBefore("_assets")}"; break }
                }
                skinForced += own
            }
            if (reason == null) importer.missingFor(skinForced).firstOrNull()?.let { reason = "bundle $it missing from the donor" }
            if (reason != null) { skipped += "$short ($reason)"; continue }
            forced += skinForced
            replacing += skinReplacing
            chosen += o to charObj
            names += short
        }
        if (skipped.isNotEmpty()) log("Skipped: ${skipped.joinToString()}")
        if (chosen.isEmpty()) {
            log("Nothing to backport")
            return Result(emptyList(), skipped, 0, 0)
        }

        // Addressables content for the skins.
        val assets = importer.import(forced, replacing)
        log("Imported $assets addressable assets from ${forced.size} bundles (${replacing.size} replacing this version's)")
        if (updateLocalization) importer.replaceLocalization()

        // Config objects.
        val rarities = tSkins.associate { it.asJsonObject.get("dataTag").asInt to it.asJsonObject.get("rarity").asInt }
        val background = HashMap<Int, ByteArray>()
        if (skinTree.child("_backgroundMaterial") != null) {
            for (ref in tConfigs) {
                val c = t.obj(ref.pathId) ?: continue
                val id = (t.read(c)["_id"] as Map<*, *>)["_id"] as Int
                val r = t.fieldRanges(c).getValue("_backgroundMaterial")
                background.putIfAbsent(rarities[id] ?: continue, c.data.copyOfRange(r[0], r[1]))
            }
        }
        val charType = tNames.values.firstOrNull { (t.read(it)["m_Name"] as String).startsWith("CharacterDataConfig_") }?.typeIndex
            ?: error("No CharacterDataConfig in this version's config bundle")
        val added = ArrayList<SerializedFile.PPtr>()
        for ((skin, character) in chosen) {
            if (character != null && t.obj(character.pathId) == null) {
                t.objects += SerializedFile.Obj(character.pathId, charType, t.convert(d, character, t.types[charType].root!!))
            }
            val tag = ((d.read(skin)["_id"] as Map<*, *>)["_id"]) as Int
            val overrides = HashMap<String, ByteArray>()
            if (skinTree.child("_backgroundMaterial") != null && d.tree(skin).child("_backgroundMaterial") == null) {
                val rarity = dSkins[tag]!!.asJsonObject.get("rarity").asInt
                overrides["_backgroundMaterial"] = background[rarity] ?: background.values.firstOrNull() ?: SerializedFile.pptr(0, 0)
            }
            t.objects += SerializedFile.Obj(skin.pathId, skinType, t.convert(d, skin, skinTree, overrides))
            added += SerializedFile.PPtr(0, skin.pathId)
        }
        val list = ByteArrayOutputStream()
        val all = tConfigs + added
        list.write(SerializedFile.le32(all.size))
        all.forEach { list.write(SerializedFile.pptr(it.fileId, it.pathId)) }
        collection.data = t.convert(t, collection, t.tree(collection), mapOf("_configs" to list.toByteArray()))
        tNode.data = t.write()
        val written = tBundle.write()
        target.write(tPath, written)
        clearCrc(tCat, tEntry, written.size)

        // Gamedata.
        for ((skin, _) in chosen) {
            val tag = ((d.read(skin)["_id"] as Map<*, *>)["_id"]) as Int
            val entry = dSkins[tag]!!.deepCopy().asJsonObject
            if ((entry.get("unlockType")?.asInt ?: 0) > MAX_UNLOCK_TYPE) entry.addProperty("unlockType", FUTURE_UPDATE)
            tSkins.add(entry)
        }
        tGame.write("surferskins", tSkinsFile)
        tGame.save()
        importer.save()
        log("Added ${names.size} skins: ${names.joinToString()}")
        log("Copied ${importer.copied} bundles into the APK, ${importer.remote} left to download from SYBO's CDN")
        return Result(names, skipped, importer.copied, importer.remote)
    }

    private fun configBundle(c: AddressablesCatalog): Int? =
        c.entries.indices.firstOrNull { c.isBundle(it) && c.fileName(it).startsWith(CONFIG_BUNDLE) }

    private fun bundlePath(c: AddressablesCatalog, e: Int) =
        "assets/aa/" + c.internalId(e).removePrefix(AddressablesCatalog.RUNTIME_PATH).trimStart('/')

    private fun sameExternal(d: SerializedFile, t: SerializedFile, fileId: Int) =
        fileId == 0 || d.externals.getOrNull(fileId - 1) == t.externals.getOrNull(fileId - 1)

    private fun collectRefs(v: Any?, out: MutableSet<String>) {
        when (v) {
            is SerializedFile.Ref -> if (v.guid.isNotEmpty()) out += v.guid
            is Map<*, *> -> v.values.forEach { collectRefs(it, out) }
            is List<*> -> v.forEach { collectRefs(it, out) }
        }
    }

    /** Every object pointer of [objs] leads to an object of this version (same external file) or to a copied one. */
    private fun pointersResolve(d: SerializedFile, t: SerializedFile, objs: List<SerializedFile.Obj>, copied: List<SerializedFile.Obj>): Boolean {
        val copiedIds = copied.map { it.pathId }.toSet() + objs.map { it.pathId }
        fun ok(v: Any?): Boolean = when (v) {
            is SerializedFile.PPtr -> v.pathId == 0L || if (v.fileId == 0) t.obj(v.pathId) != null || v.pathId in copiedIds ||
                d.obj(v.pathId)?.let { o -> o.pathId in copiedIds } == true else sameExternal(d, t, v.fileId)
            is Map<*, *> -> v.values.all { ok(it) }
            is List<*> -> v.all { ok(it) }
            else -> true
        }
        return objs.all { o -> ok(d.read(o)) }
    }

    /** The config bundle is no longer the one the catalog's CRC was computed for. */
    private fun clearCrc(c: AddressablesCatalog, e: Int, size: Int) {
        val raw = c.extraRaw(e) ?: return
        val options = c.bundleOptions(e) ?: return
        options.addProperty("m_Crc", 0)
        options.addProperty("m_BundleSize", size)
        var p = 1
        p += 1 + (raw[p].toInt() and 0xFF)
        p += 1 + (raw[p].toInt() and 0xFF)
        val json = GsonBuilder().disableHtmlEscaping().create().toJson(options).toByteArray(Charsets.UTF_16LE)
        val out = ByteArrayOutputStream()
        out.write(raw, 0, p)
        out.write(SerializedFile.le32(json.size))
        out.write(json)
        c.entries[e][4] = c.addExtra(out.toByteArray())
    }

    companion object {
        private const val CONFIG_BUNDLE = "sybo.subway2.config-builtin_"
        private const val COLLECTION = "RemoteSurferSkinConfigCollection"
        /** 2.2.1's ItemUnlockType ends at Campaign (9); newer types such as Purchasable (10) become FutureUpdate. */
        private const val MAX_UNLOCK_TYPE = 9
        private const val FUTURE_UPDATE = 6
    }
}
