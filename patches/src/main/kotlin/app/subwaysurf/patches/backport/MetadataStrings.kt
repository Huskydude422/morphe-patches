package app.subwaysurf.patches.backport

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Same-length edits of string literals in an IL2CPP global-metadata.dat (v24 to v31 share the layout used here:
 * header int32 sanity, int32 version, then stringLiteral {offset,size} and stringLiteralData {offset,size}).
 */
internal object MetadataStrings {
    private const val SANITY = 0xFAB11BAF.toInt()

    /** Replaces each literal equal to a key with its value. Returns the keys that were replaced or already were. */
    fun replace(metadata: ByteArray, replacements: Map<String, String>): List<String> {
        val h = ByteBuffer.wrap(metadata).order(ByteOrder.LITTLE_ENDIAN)
        require(h.getInt(0) == SANITY) { "global-metadata.dat has an unexpected header (encrypted or not IL2CPP?)" }
        val version = h.getInt(4)
        require(version in 24..31) { "Unsupported IL2CPP metadata version $version" }
        val tableOffset = h.getInt(8)
        val tableSize = h.getInt(12)
        val dataOffset = h.getInt(16)

        fun literals(text: ByteArray) = (0 until tableSize / 8).mapNotNull { i ->
            val length = h.getInt(tableOffset + i * 8)
            val at = dataOffset + h.getInt(tableOffset + i * 8 + 4)
            at.takeIf { length == text.size && text.indices.all { j -> metadata[at + j] == text[j] } }
        }

        val done = mutableListOf<String>()
        for ((from, to) in replacements) {
            val a = from.encodeToByteArray()
            val b = to.encodeToByteArray()
            require(a.size == b.size) { "Replacement for '$from' must keep its length" }
            val sites = literals(a)
            sites.forEach { b.copyInto(metadata, it) }
            if (sites.isNotEmpty() || literals(b).isNotEmpty()) done += from
        }
        return done
    }
}
