package app.subwaysurf.patches.backport

import java.io.Closeable
import java.io.File
import java.util.zip.ZipFile

/** Minimal file access so the backport logic runs the same on the patched APK and on a donor. */
internal interface ApkFiles {
    fun read(path: String): ByteArray?
    fun write(path: String, data: ByteArray)
    fun exists(path: String): Boolean = read(path) != null

    /** The path of some file with this name, for donors that keep bundles in an unexpected folder. */
    fun findByName(name: String): String? = null
}

/** The APK being patched, through the patcher's `get(path, copy)`. */
internal class PatchedApkFiles(private val get: (String) -> File) : ApkFiles {
    override fun read(path: String): ByteArray? = get(path).takeIf { it.isFile }?.readBytes()
    override fun exists(path: String) = get(path).isFile
    override fun write(path: String, data: ByteArray) {
        val file = get(path)
        file.parentFile?.mkdirs()
        file.writeBytes(data)
    }
}

/** A plain directory laid out like an extracted APK. Used by the tests and by donor folders. */
internal class DirectoryApkFiles(private val root: File) : ApkFiles {
    override fun read(path: String): ByteArray? = File(root, path).takeIf { it.isFile }?.readBytes()
    override fun exists(path: String) = File(root, path).isFile
    override fun findByName(name: String): String? =
        root.walkTopDown().firstOrNull { it.isFile && it.name == name }?.relativeTo(root)?.invariantSeparatorsPath
    override fun write(path: String, data: ByteArray) {
        val file = File(root, path)
        file.parentFile?.mkdirs()
        file.writeBytes(data)
    }
}

/**
 * The newer game version that characters are copied from (read only).
 *
 * Accepts a single .apk, a split bundle (.apks / .xapk / .apkm, i.e. a zip of .apk files, in which
 * case the files are looked up in every split, base first) or a directory of an extracted APK.
 */
internal class DonorApk(source: File) : ApkFiles, Closeable {
    private val zips = mutableListOf<ZipFile>()
    private val directory: File?
    private val temps = mutableListOf<File>()

    init {
        require(source.exists()) { "Donor not found: $source" }
        if (source.isDirectory) {
            directory = source
        } else {
            directory = null
            val outer = ZipFile(source)
            if (outer.getEntry("AndroidManifest.xml") != null) {
                zips += outer
            } else {
                val splits = outer.entries().asSequence().filter { !it.isDirectory && it.name.endsWith(".apk") }
                    .sortedBy { if (it.name.substringAfterLast('/').startsWith("base")) 0 else 1 }.toList()
                require(splits.isNotEmpty()) { "Donor $source is neither an APK nor a bundle of APKs" }
                for (entry in splits) {
                    val temp = File.createTempFile("donor-split-", ".apk").also { it.deleteOnExit() }
                    outer.getInputStream(entry).use { input -> temp.outputStream().use { input.copyTo(it) } }
                    temps += temp
                    zips += ZipFile(temp)
                }
                outer.close()
            }
        }
    }

    override fun read(path: String): ByteArray? {
        directory?.let { return File(it, path).takeIf { f -> f.isFile }?.readBytes() }
        for (zip in zips) {
            val entry = zip.getEntry(path) ?: continue
            return zip.getInputStream(entry).use { it.readBytes() }
        }
        return null
    }

    override fun exists(path: String): Boolean {
        directory?.let { return File(it, path).isFile }
        return zips.any { it.getEntry(path) != null }
    }

    private val byName: Map<String, String> by lazy {
        val map = HashMap<String, String>()
        directory?.walkTopDown()?.filter { it.isFile }?.forEach { map.putIfAbsent(it.name, it.relativeTo(directory).invariantSeparatorsPath) }
        for (zip in zips) zip.entries().asSequence().filter { !it.isDirectory }
            .forEach { map.putIfAbsent(it.name.substringAfterLast('/'), it.name) }
        map
    }

    override fun findByName(name: String): String? = byName[name]

    override fun write(path: String, data: ByteArray) = throw UnsupportedOperationException("The donor is read only")

    override fun close() {
        zips.forEach { runCatching { it.close() } }
        temps.forEach { it.delete() }
    }
}
