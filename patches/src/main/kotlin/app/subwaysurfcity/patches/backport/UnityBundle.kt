package app.subwaysurfcity.patches.backport

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * A UnityFS AssetBundle (format 6 to 8, uncompressed / LZ4 / LZ4HC blocks), read whole into memory.
 * [write] stores it uncompressed, which Unity loads like any other bundle.
 */
internal class UnityBundle(bytes: ByteArray) {
    class Node(val name: String, val flags: Int, var data: ByteArray)

    private val signature: String
    private val version: Int
    private val playerVersion: String
    private val engineVersion: String
    val nodes = ArrayList<Node>()

    init {
        var p = 0
        fun cstr(): String {
            val end = (p until bytes.size).first { bytes[it].toInt() == 0 }
            return String(bytes, p, end - p, Charsets.US_ASCII).also { p = end + 1 }
        }
        val be = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        signature = cstr()
        require(signature == "UnityFS") { "Not a UnityFS bundle ($signature)" }
        version = be.getInt(p); p += 4
        playerVersion = cstr()
        engineVersion = cstr()
        p += 8 // total size
        val infoCompressed = be.getInt(p)
        val infoSize = be.getInt(p + 4)
        val flags = be.getInt(p + 8)
        p += 12
        if (version >= 7) p = (p + 15) and 15.inv()
        val infoRaw = if (flags and 0x80 != 0) bytes.copyOfRange(bytes.size - infoCompressed, bytes.size)
        else bytes.copyOfRange(p, p + infoCompressed).also { p += infoCompressed }
        val info = decompress(infoRaw, infoSize, flags and 0x3F)
        if (flags and 0x200 != 0) p = (p + 15) and 15.inv()

        val ib = ByteBuffer.wrap(info).order(ByteOrder.BIG_ENDIAN)
        var q = 16
        val blockCount = ib.getInt(q); q += 4
        val data = ByteArrayOutputStream()
        repeat(blockCount) {
            val u = ib.getInt(q)
            val c = ib.getInt(q + 4)
            val f = ib.getShort(q + 8).toInt()
            q += 10
            data.write(decompress(bytes.copyOfRange(p, p + c), u, f and 0x3F))
            p += c
        }
        val all = data.toByteArray()
        val nodeCount = ib.getInt(q); q += 4
        repeat(nodeCount) {
            val off = ib.getLong(q)
            val size = ib.getLong(q + 8)
            val f = ib.getInt(q + 16)
            q += 20
            val end = (q until info.size).first { info[it].toInt() == 0 }
            val name = String(info, q, end - q, Charsets.UTF_8)
            q = end + 1
            nodes += Node(name, f, all.copyOfRange(off.toInt(), (off + size).toInt()))
        }
    }

    fun node(predicate: (Node) -> Boolean) = nodes.first(predicate)

    fun write(): ByteArray {
        val payload = ByteArrayOutputStream()
        val offsets = nodes.map { n -> payload.size().toLong().also { payload.write(n.data) } }
        val data = payload.toByteArray()
        val blockSize = 0x20000
        val blocks = (data.indices step blockSize).map { minOf(blockSize, data.size - it) }

        val info = ByteArrayOutputStream()
        val ib = ByteBuffer.allocate(16 + 4 + blocks.size * 10 + 4).order(ByteOrder.BIG_ENDIAN)
        ib.put(ByteArray(16)).putInt(blocks.size)
        blocks.forEach { ib.putInt(it).putInt(it).putShort(0) }
        ib.putInt(nodes.size)
        info.write(ib.array())
        for ((i, n) in nodes.withIndex()) {
            info.write(ByteBuffer.allocate(20).order(ByteOrder.BIG_ENDIAN)
                .putLong(offsets[i]).putLong(n.data.size.toLong()).putInt(n.flags).array())
            info.write(n.name.toByteArray(Charsets.UTF_8)); info.write(0)
        }
        val infoBytes = info.toByteArray()

        val head = ByteArrayOutputStream()
        fun cstr(s: String) { head.write(s.toByteArray(Charsets.US_ASCII)); head.write(0) }
        cstr(signature)
        head.write(ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(version).array())
        cstr(playerVersion); cstr(engineVersion)
        val sizeAt = head.size()
        head.write(ByteArray(8))
        // flags: uncompressed directory right after the header (0x40), padded before the blocks (0x200).
        val flags = 0x40 or (if (version >= 7) 0x200 else 0)
        head.write(ByteBuffer.allocate(12).order(ByteOrder.BIG_ENDIAN).putInt(infoBytes.size).putInt(infoBytes.size).putInt(flags).array())
        fun pad16() { while (head.size() % 16 != 0) head.write(0) }
        if (version >= 7) pad16()
        head.write(infoBytes)
        if (flags and 0x200 != 0) pad16()
        head.write(data)
        val out = head.toByteArray()
        ByteBuffer.wrap(out).order(ByteOrder.BIG_ENDIAN).putLong(sizeAt, out.size.toLong())
        return out
    }

    companion object {
        private fun decompress(src: ByteArray, size: Int, type: Int): ByteArray = when (type) {
            0 -> src
            2, 3 -> lz4(src, size)
            else -> error("Unsupported bundle compression $type (LZMA bundles are not supported)")
        }

        fun lz4(src: ByteArray, size: Int): ByteArray {
            val dst = ByteArray(size)
            var i = 0
            var o = 0
            while (i < src.size) {
                val token = src[i++].toInt() and 0xFF
                var len = token ushr 4
                if (len == 15) while (true) { val b = src[i++].toInt() and 0xFF; len += b; if (b != 255) break }
                System.arraycopy(src, i, dst, o, len); i += len; o += len
                if (i >= src.size) break
                val off = (src[i].toInt() and 0xFF) or ((src[i + 1].toInt() and 0xFF) shl 8); i += 2
                var m = token and 15
                if (m == 15) while (true) { val b = src[i++].toInt() and 0xFF; m += b; if (b != 255) break }
                m += 4
                var s = o - off
                repeat(m) { dst[o++] = dst[s++] }
            }
            require(o == size) { "LZ4 block decoded to $o bytes, expected $size" }
            return dst
        }
    }
}
