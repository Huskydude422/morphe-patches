package app.subwaysurf.patches.backport

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64

/**
 * Reader and writer for an Addressables 1.x JSON content catalog (assets/aa/catalog.json).
 *
 * The catalog keeps its locations in four base64 blobs:
 *   m_KeyDataString    int32 count, then serialized key objects (0 = ASCII string, 4 = int32, ...)
 *   m_BucketDataString int32 count, then per key: int32 offset into the key blob, int32 n, n entry indices
 *   m_EntryDataString  int32 count, then per entry 7 int32: internalId, provider, dependencyKey,
 *                      dependencyHash, extraDataOffset, primaryKey, resourceType
 *   m_ExtraDataString  serialized objects, here the AssetBundleRequestOptions JSON of each bundle
 * Keys are kept as their raw bytes so unchanged keys are written back exactly as they were read.
 */
internal class AddressablesCatalog(json: ByteArray) {
    class Key(val raw: ByteArray) {
        override fun equals(other: Any?) = other is Key && raw.contentEquals(other.raw)
        override fun hashCode() = raw.contentHashCode()
        val text: String?
            get() = when (raw[0].toInt()) {
                0 -> String(raw, 5, le(raw, 1), Charsets.US_ASCII)
                1 -> String(raw, 5, le(raw, 1), Charsets.UTF_16LE)
                else -> null
            }

        companion object {
            fun ascii(s: String): Key {
                val b = s.toByteArray(Charsets.US_ASCII)
                return Key(byteArrayOf(0) + int32(b.size) + b)
            }

            fun int(v: Int) = Key(byteArrayOf(4) + int32(v))
        }
    }

    val root: JsonObject = JsonParser.parseString(json.decodeToString()).asJsonObject
    private val internalIds: MutableList<String> = root.getAsJsonArray("m_InternalIds").map { it.asString }.toMutableList()
    private val prefixes: List<String> =
        root.getAsJsonArray("m_InternalIdPrefixes")?.map { it.asString } ?: emptyList()
    private val providerIds: MutableList<String> = root.getAsJsonArray("m_ProviderIds").map { it.asString }.toMutableList()
    private val resourceTypes: JsonArray = root.getAsJsonArray("m_resourceTypes")

    val keys = ArrayList<Key>()
    val buckets = ArrayList<MutableList<Int>>()
    val entries = ArrayList<IntArray>()
    private val extra = ByteArrayOutputStream()
    private val keyIndex = HashMap<Key, Int>()
    private val usedIntKeys = HashSet<Int>()

    init {
        require(root.has("m_KeyDataString")) {
            "Unsupported catalog format (expected an Addressables 1.x JSON catalog with m_KeyDataString)"
        }
        val keyData = b64(root, "m_KeyDataString")
        val bucketData = ByteBuffer.wrap(b64(root, "m_BucketDataString")).order(ByteOrder.LITTLE_ENDIAN)
        val offsets = ArrayList<Int>()
        repeat(bucketData.int) {
            offsets += bucketData.int
            buckets += MutableList(bucketData.int) { bucketData.int }
        }
        require(le(keyData, 0) == offsets.size) { "Catalog key and bucket counts differ" }
        for ((i, offset) in offsets.withIndex()) {
            // The next key's offset bounds this one exactly; the type is only parsed for the last key.
            val next = offsets.getOrNull(i + 1)
            val end = if (next != null && next > offset) next else objectEnd(keyData, offset)
            val key = Key(keyData.copyOfRange(offset, end))
            keys += key
            keyIndex.putIfAbsent(key, i)
            if (key.raw[0].toInt() == 4) usedIntKeys += le(key.raw, 1)
        }
        val entryData = ByteBuffer.wrap(b64(root, "m_EntryDataString")).order(ByteOrder.LITTLE_ENDIAN)
        repeat(entryData.int) { entries += IntArray(7) { entryData.int } }
        extra.write(b64(root, "m_ExtraDataString"))
    }

    private val extraBytes: ByteArray get() = extra.toByteArray()
    private var extraCache: ByteArray? = null
    private fun extraSnapshot(): ByteArray = extraCache ?: extraBytes.also { extraCache = it }

    // ---- reading ----

    /** The internal id of an entry, with an Addressables "<prefixIndex>#rest" shortening expanded. */
    fun internalId(entry: Int): String {
        val id = internalIds[entries[entry][0]]
        if (prefixes.isNotEmpty()) {
            val hash = id.lastIndexOf('#')
            if (hash > 0) id.substring(0, hash).toIntOrNull()?.let { return prefixes[it] + id.substring(hash + 1) }
        }
        return id
    }

    fun fileName(entry: Int) = internalId(entry).substringAfterLast('/')
    fun provider(entry: Int) = providerIds[entries[entry][1]]
    fun resourceType(entry: Int): JsonObject = resourceTypes[entries[entry][6]].asJsonObject

    /** The raw serialized extra-data object of an entry, or null. */
    fun extraRaw(entry: Int): ByteArray? {
        val offset = entries[entry][4]
        if (offset < 0) return null
        val data = extraSnapshot()
        return data.copyOfRange(offset, objectEnd(data, offset))
    }

    /** The AssetBundleRequestOptions of a bundle entry (m_BundleName, m_Hash, ...), or null. */
    fun bundleOptions(entry: Int): JsonObject? {
        val raw = extraRaw(entry) ?: return null
        if (raw[0].toInt() != 7) return null
        var p = 1
        p += 1 + (raw[p].toInt() and 0xFF)
        val classLength = raw[p].toInt() and 0xFF
        val className = String(raw, p + 1, classLength, Charsets.US_ASCII)
        p += 1 + classLength
        if (!className.endsWith("AssetBundleRequestOptions")) return null
        val length = le(raw, p)
        return JsonParser.parseString(String(raw, p + 4, length, Charsets.UTF_16LE)).asJsonObject
    }

    fun isBundle(entry: Int) = bundleOptions(entry) != null || internalId(entry).endsWith(".bundle")

    /** Bundle entries this entry depends on (its dependency key's bucket). */
    fun dependencies(entry: Int): List<Int> {
        val dk = entries[entry][2]
        return if (dk < 0) emptyList() else buckets[dk]
    }

    fun keyOf(key: Key): Int? = keyIndex[key]
    fun keyOf(text: String): Int? = keyIndex[Key.ascii(text)]

    private var reverse: Array<MutableList<Int>>? = null

    /** The keys whose bucket lists this entry, i.e. every address it can be loaded by. */
    fun keysOf(entry: Int): List<Int> {
        val r = reverse ?: Array(entries.size) { mutableListOf<Int>() }.also { arr ->
            for ((k, bucket) in buckets.withIndex()) bucket.forEach { e -> if (e < arr.size) arr[e] += k }
            reverse = arr
        }
        return if (entry < r.size) r[entry] else emptyList()
    }

    private var bundleNameIndex: Map<String, Int>? = null

    /** A bundle entry of this catalog with the given internal AssetBundle name (m_BundleName). */
    fun bundleByName(bundleName: String): Int? {
        val index = bundleNameIndex ?: HashMap<String, Int>().also { map ->
            for (e in entries.indices) bundleOptions(e)?.get("m_BundleName")?.asString?.let { map.putIfAbsent(it, e) }
            bundleNameIndex = map
        }
        return index[bundleName]
    }

    fun bundleByFileName(fileName: String): Int? =
        keyOf(fileName)?.let { k -> buckets[k].firstOrNull { e -> fileName(e) == fileName } }

    // ---- writing ----

    fun addKey(key: Key): Int = keyIndex.getOrPut(key) {
        keys += key
        buckets.add(mutableListOf())
        if (key.raw[0].toInt() == 4) usedIntKeys += le(key.raw, 1)
        keys.size - 1
    }

    /** A fresh int32 key whose bucket is the given dependency list, as the build writes them. */
    fun addDependencyKey(dependencies: List<Int>): Int {
        var v = dependencies.fold(17) { h, d -> h * 31 + d } xor 0x5BAC0000
        while (v in usedIntKeys) v++
        val k = addKey(Key.int(v))
        buckets[k].addAll(dependencies)
        return k
    }

    fun addExtra(raw: ByteArray): Int {
        val offset = extra.size()
        extra.write(raw)
        extraCache = null
        return offset
    }

    fun providerIndex(id: String): Int = providerIds.indexOf(id).takeIf { it >= 0 }
        ?: run { providerIds += id; providerIds.size - 1 }

    fun resourceTypeIndex(type: JsonObject): Int {
        for (i in 0 until resourceTypes.size()) if (resourceTypes[i] == type) return i
        resourceTypes.add(type.deepCopy())
        return resourceTypes.size() - 1
    }

    fun addEntry(
        internalId: String,
        provider: Int,
        dependencyKey: Int,
        dependencyHash: Int,
        extraOffset: Int,
        primaryKey: Int,
        resourceType: Int,
    ): Int {
        internalIds += internalId
        entries += intArrayOf(internalIds.size - 1, provider, dependencyKey, dependencyHash, extraOffset, primaryKey, resourceType)
        reverse = null
        bundleNameIndex = null
        return entries.size - 1
    }

    fun toBytes(): ByteArray {
        val keyBlob = ByteArrayOutputStream()
        keyBlob.write(int32(keys.size))
        val offsets = IntArray(keys.size)
        for ((i, k) in keys.withIndex()) {
            offsets[i] = keyBlob.size()
            keyBlob.write(k.raw)
        }
        val bucketBlob = ByteArrayOutputStream()
        bucketBlob.write(int32(buckets.size))
        for ((i, bucket) in buckets.withIndex()) {
            bucketBlob.write(int32(offsets[i]))
            bucketBlob.write(int32(bucket.size))
            bucket.forEach { bucketBlob.write(int32(it)) }
        }
        val entryBlob = ByteArrayOutputStream()
        entryBlob.write(int32(entries.size))
        entries.forEach { e -> e.forEach { entryBlob.write(int32(it)) } }

        val enc = Base64.getEncoder()
        root.add("m_InternalIds", JsonArray().apply { internalIds.forEach { add(it) } })
        root.add("m_ProviderIds", JsonArray().apply { providerIds.forEach { add(it) } })
        root.addProperty("m_KeyDataString", enc.encodeToString(keyBlob.toByteArray()))
        root.addProperty("m_BucketDataString", enc.encodeToString(bucketBlob.toByteArray()))
        root.addProperty("m_EntryDataString", enc.encodeToString(entryBlob.toByteArray()))
        root.addProperty("m_ExtraDataString", enc.encodeToString(extraBytes))
        return GsonBuilder().serializeNulls().disableHtmlEscaping().create().toJson(root).encodeToByteArray()
    }

    companion object {
        const val RUNTIME_PATH = "{UnityEngine.AddressableAssets.Addressables.RuntimePath}"

        private fun b64(root: JsonObject, name: String): ByteArray = Base64.getDecoder().decode(root.get(name).asString)

        internal fun le(b: ByteArray, at: Int): Int =
            (b[at].toInt() and 0xFF) or ((b[at + 1].toInt() and 0xFF) shl 8) or
                ((b[at + 2].toInt() and 0xFF) shl 16) or ((b[at + 3].toInt() and 0xFF) shl 24)

        internal fun int32(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte())

        /** End offset of the serialized object (Addressables SerializationUtilities.ObjectType) at [at]. */
        internal fun objectEnd(b: ByteArray, at: Int): Int = when (val type = b[at].toInt()) {
            0, 1 -> at + 5 + le(b, at + 1)
            2 -> at + 3
            3, 4 -> at + 5
            5 -> at + 2 + (b[at + 1].toInt() and 0xFF) // Hash128 as a length-prefixed string
            7 -> {
                var p = at + 1
                p += 1 + (b[p].toInt() and 0xFF)
                p += 1 + (b[p].toInt() and 0xFF)
                p + 4 + le(b, p)
            }
            else -> error("Unsupported catalog object type $type at offset $at")
        }
    }
}
