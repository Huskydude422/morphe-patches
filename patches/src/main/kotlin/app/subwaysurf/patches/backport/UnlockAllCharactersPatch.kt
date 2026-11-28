package app.subwaysurf.patches.backport

import app.morphe.patcher.patch.rawResourcePatch
import com.google.gson.JsonArray

/**
 * Every character and outfit becomes owned, using the game's own starting-characters mechanism:
 * CharactersInventoryInitializer adds each entry of characters.json defaultCharacters.startingCharacters
 * that the profile doesn't have (CharacterOutfitIdentifier.FromID accepts "id" and "id.outfit", and
 * CharactersInventoryModel.AddCharacter skips outfits already owned).
 *
 * Runs in finalize, after "Backport Characters", so backported characters are included too.
 */
@Suppress("unused")
val subwayUnlockAllCharactersPatch = rawResourcePatch(
    name = "Subway Surfers Unlock All Characters",
    description = "Owns every character and outfit from the start, including backported ones. Meant for this " +
        "offline build. If a profile created before patching doesn't get them, clear the app's data once.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF_3_42_2)
    dependsOn(subwayBuiltinGamedataOnlyPatch)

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
