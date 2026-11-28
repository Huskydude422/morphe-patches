package app.subwaysurf.patches.backport

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/**
 * The built-in gamedata under assets/tower, as SYBO.Tower reads it.
 *
 * The files form a hash chain, and the game rejects a built-in object whose hash does not match
 * ("Built-in gamedata object hash mismatch at path: ..."):
 *   client/manifest.json   "gamedata": SHA-1 of the plaintext gamedata/manifest.json
 *   gamedata/manifest.json "objects": { name: { "filename", "key": SHA-1 of that object's plaintext } }
 * Object files are stored under their lower-cased filename.
 */
internal class TowerGamedata(private val files: ApkFiles, private val root: String = "assets/tower") {
    private val clientPath = "$root/client/manifest.json"
    private val manifestPath = "$root/gamedata/manifest.json"

    private val compact = GsonBuilder().serializeNulls().disableHtmlEscaping().create()
    private val pretty = GsonBuilder().serializeNulls().disableHtmlEscaping().setPrettyPrinting().create()

    val client: JsonObject
    val manifest: JsonObject
    private val encrypted: Boolean
    private var dirty = false

    init {
        val (clientPlain, clientEncrypted) = TowerCrypto.open(
            files.read(clientPath) ?: error("$clientPath not found"),
        )
        val (manifestPlain, _) = TowerCrypto.open(files.read(manifestPath) ?: error("$manifestPath not found"))
        client = JsonParser.parseString(clientPlain.decodeToString()).asJsonObject
        manifest = JsonParser.parseString(manifestPlain.decodeToString()).asJsonObject
        encrypted = clientEncrypted
    }

    val version: String get() = client.get("version")?.asString ?: "?"

    private val objects: JsonObject get() = manifest.getAsJsonObject("objects")

    /** Object names are matched ignoring case ("playerprofile" finds "playerProfile"). */
    private fun key(name: String) = if (objects.has(name)) name else objects.keySet().firstOrNull { it.equals(name, true) } ?: name

    fun has(name: String) = objects.has(key(name))

    private fun pathOf(name: String): String {
        val filename = objects.getAsJsonObject(key(name))?.get("filename")?.asString
            ?: error("Gamedata object '$name' is not in $manifestPath")
        val exact = "$root/gamedata/$filename"
        return if (files.exists(exact)) exact else "$root/gamedata/${filename.lowercase()}"
    }

    fun read(name: String): JsonObject {
        val path = pathOf(name)
        val (plain, _) = TowerCrypto.open(files.read(path) ?: error("$path not found"))
        return JsonParser.parseString(plain.decodeToString()).asJsonObject
    }

    fun write(name: String, value: JsonObject) {
        val plain = compact.toJson(value).encodeToByteArray()
        files.write(pathOf(name), seal(plain))
        objects.getAsJsonObject(key(name)).addProperty("key", TowerCrypto.sha1Hex(plain))
        dirty = true
    }

    /** Writes the gamedata manifest and the client manifest so the hash chain matches again. */
    fun save() {
        if (!dirty) return
        val manifestPlain = compact.toJson(manifest).encodeToByteArray()
        files.write(manifestPath, seal(manifestPlain))
        client.addProperty("gamedata", TowerCrypto.sha1Hex(manifestPlain))
        files.write(clientPath, seal(pretty.toJson(client).encodeToByteArray()))
        dirty = false
    }

    private fun seal(plain: ByteArray) = if (encrypted) TowerCrypto.encrypt(plain) else plain
}
