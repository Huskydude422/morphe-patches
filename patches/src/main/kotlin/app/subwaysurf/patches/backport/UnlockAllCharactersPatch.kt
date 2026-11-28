package app.subwaysurf.patches.backport

import app.morphe.patcher.patch.rawResourcePatch
import com.google.gson.JsonArray

/**
 * Every character and outfit becomes owned, using the game's own starting-characters mechanism:
 * CharactersInventoryInitializer adds each entry of characters.json defaultCharacters.startingCharacters
 * that the profile doesn't have (CharacterOutfitIdentifier.FromID accepts "id" and "id.outfit", and
 * CharactersInventoryModel.AddCharacter skips outfits already owned).
 *
 * That initializer only runs for a new profile, and CharacterInventoryEnsureInitialDataSanitizer, which runs
 * when a profile is loaded, returns early when the inventory isn't empty (`if (characters.Count != 0) return`).
 * The patch drops that early return in the arm64 libil2cpp.so, so an existing profile is topped up with the
 * whole list on every load as well.
 *
 * The gamedata part runs in finalize, after "Backport Characters", so backported characters are included too.
 */

/** CharacterInventoryEnsureInitialDataSanitizer.Sanitize in 3.42.2, ending with `cbnz w0, <return>`. */
private val SANITIZER_EARLY_RETURN = byteArrayOf(
    0x40, 0x06, 0x00, 0xB4.toByte(), 0x48, 0xFA.toByte(), 0x00, 0xD0.toByte(),
    0x08, 0xDD.toByte(), 0x45, 0xF9.toByte(), 0x94.toByte(), 0x22, 0x40, 0xF9.toByte(),
    0x01, 0x01, 0x40, 0xF9.toByte(), 0x7E, 0x2F, 0x20, 0x94.toByte(),
    0xA0.toByte(), 0x04, 0x00, 0x35,
)
private val NOP = byteArrayOf(0x1F, 0x20, 0x03, 0xD5.toByte())
@Suppress("unused")
val subwayUnlockAllCharactersPatch = rawResourcePatch(
    name = "Subway Surfers Unlock All Characters",
    description = "Owns every character and outfit from the start, including backported ones. Meant for this " +
        "offline build. If a profile created before patching doesn't get them, clear the app's data once.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF_3_42_2)
    dependsOn(subwayBuiltinGamedataOnlyPatch)

    execute {
        val lib = get("lib/arm64-v8a/libil2cpp.so", true)
        val bytes = lib.readBytes()
        var at = -1
        var count = 0
        var i = 0
        while (i <= bytes.size - SANITIZER_EARLY_RETURN.size) {
            var match = true
            for (j in SANITIZER_EARLY_RETURN.indices) if (bytes[i + j] != SANITIZER_EARLY_RETURN[j]) { match = false; break }
            if (match) { at = i; count++ }
            i++
        }
        require(count == 1) { "CharacterInventoryEnsureInitialDataSanitizer.Sanitize not found ($count matches)" }
        NOP.copyInto(bytes, at + SANITIZER_EARLY_RETURN.size - NOP.size)
        lib.writeBytes(bytes)
    }

    finalize {
        val game = TowerGamedata(PatchedApkFiles { path -> get(path, true) })
        val file = game.read("characters")
        val characters = file.getAsJsonObject("characters")
        val defaults = file.getAsJsonObject("defaultCharacters")
        val starting = defaults.getAsJsonArray("startingCharacters") ?: JsonArray().also { defaults.add("startingCharacters", it) }

        val present = starting.map { it.asString }.toMutableSet()
        var added = 0
        for ((id, value) in characters.entrySet()) {
            for (outfit in value.asJsonObject.getAsJsonArray("outfits")) {
                val outfitId = outfit.asJsonObject.get("id").asString
                val ref = if (outfitId == "default") id else "$id.$outfitId"
                if (present.add(ref)) { starting.add(ref); added++ }
            }
        }
        game.write("characters", file)
        game.save()
        println("[unlock] ${characters.size()} characters, $added outfits added to the starting set")
    }
}
