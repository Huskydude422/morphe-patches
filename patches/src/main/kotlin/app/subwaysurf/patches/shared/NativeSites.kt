package app.subwaysurf.patches.shared

import java.io.File

/**
 * One instruction-level edit of libil2cpp.so: find [anchor] (it must occur exactly once) and write
 * [replacement] at [offset] bytes into it.
 */
class NativeSite(val label: String, anchor: String, val offset: Int, replacement: String) {
    val anchor = hex(anchor)
    val replacement = hex(replacement)
}

internal fun hex(s: String) = ByteArray(s.length / 2) { s.substring(2 * it, 2 * it + 2).toInt(16).toByte() }

private fun indexOfUnique(bytes: ByteArray, anchor: ByteArray): Int {
    var at = -1
    val first = anchor[0]
    var i = 0
    val last = bytes.size - anchor.size
    while (i <= last) {
        if (bytes[i] == first) {
            var j = 1
            while (j < anchor.size && bytes[i + j] == anchor[j]) j++
            if (j == anchor.size) {
                if (at >= 0) return -2
                at = i
            }
        }
        i++
    }
    return at
}

/**
 * Applies the site set of whichever game version [file] is: the first set whose anchors all occur exactly
 * once. Returns that version.
 */
fun applyNativeSites(file: File, siteSets: Map<String, List<NativeSite>>): String {
    val bytes = file.readBytes()
    val report = StringBuilder()
    for ((version, sites) in siteSets) {
        val positions = sites.map { indexOfUnique(bytes, it.anchor) }
        if (positions.all { it >= 0 }) {
            sites.zip(positions).forEach { (site, at) -> site.replacement.copyInto(bytes, at + site.offset) }
            file.writeBytes(bytes)
            return version
        }
        val missing = sites.zip(positions).filter { it.second < 0 }.joinToString { it.first.label }
        report.append("\n  $version: not found: $missing")
    }
    error("This libil2cpp.so matches none of the supported versions:$report")
}
