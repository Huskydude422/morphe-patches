package app.subwaysurf.patches.backport

import app.morphe.patcher.patch.rawResourcePatch
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites
import com.google.gson.JsonArray
import com.google.gson.JsonObject

/**
 * Every character, outfit, hoverboard, board upgrade, profile portrait, frame and background becomes owned,
 * using the game's own starting-items lists in the gamedata:
 *  - characters.json   defaultCharacters.startingCharacters ("id" / "id.outfit")
 *  - boards.json       defaultBoards.startingBoards ("id" / "id.upgrade")
 *  - playerprofile.json defaultProfileItems.startingPortraits / startingFrames / startingBackgrounds
 *
 * The initializers that read those lists only run for a new profile, so three edits in the arm64 libil2cpp.so
 * make existing saves pick them up on every load as well (re-adding something owned is a no-op):
 *  - CharacterInventoryEnsureInitialDataSanitizer: drop `if (owned.Count != 0) return`.
 *  - BoardInventoryEnsureInitialDataSanitizer: jump to BoardsInventoryInitializer.Initialize (same arguments),
 *    which parses "id.upgrade" (the sanitizer passes every entry as a plain board id).
 *  - BoardsInventoryInitializer.Initialize: only pick a board when none is selected, so loading a save keeps
 *    the selected board.
 * Profile items need no code change: their sanitizer already adds every starting item on each load.
 *
 * The gamedata part runs in finalize, after the backport patches, so backported items are included too.
 */
private val SITES = linkedMapOf(
    "3.42.2" to listOf(
        NativeSite("CharacterInventoryEnsureInitialDataSanitizer.Sanitize: no early return", "400600b448fa00d008dd45f9942240f9010140f97e2f2094a0040035", 24, "1f2003d5"),
        NativeSite("BoardInventoryEnsureInitialDataSanitizer.Sanitize -> BoardsInventoryInitializer.Initialize", "fe5fbda9f65701a9f44f02a9351101b0", 0, "feeafe17"),
        NativeSite("BoardsInventoryInitializer.Initialize: keep the selected board", "730100b4e00313aae1031faa6e9b0094601e00f9", 0, "681e40f9880000b5e00313aa6e9b0094601e00f9"),
    ),
)

@Suppress("unused")
val subwayUnlockAllCharactersPatch = rawResourcePatch(
    name = "Subway Surfers Unlock All Items",
    description = "Owns every character, outfit, hoverboard, board upgrade, profile portrait and frame, including " +
        "backported ones, on new and existing saves. Meant for this offline build.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF_3_42_2)
    dependsOn(subwayBuiltinGamedataOnlyPatch)

    execute {
        applyNativeSites(get("lib/arm64-v8a/libil2cpp.so", true), SITES)
    }

    finalize {
        val game = TowerGamedata(PatchedApkFiles { path -> get(path, true) })

        val characters = game.read("characters")
        val c = addAll(characters, "defaultCharacters", "startingCharacters", characters.getAsJsonObject("characters"), "outfits", "default")
        game.write("characters", characters)

        val boards = game.read("boards")
        val b = addAll(boards, "defaultBoards", "startingBoards", boards.getAsJsonObject("boards"), "upgrades", null)
        game.write("boards", boards)

        val profile = game.read("playerprofile")
        var p = 0
        for ((kind, list) in listOf(
            "profilePortraits" to "startingPortraits",
            "profileFrames" to "startingFrames",
            "profileBackgrounds" to "startingBackgrounds",
        )) {
            val items = profile.getAsJsonObject(kind) ?: continue
            val starting = startingList(profile, "defaultProfileItems", list)
            val present = starting.map { it.asString }.toMutableSet()
            for (id in items.keySet()) if (present.add(id)) { starting.add(id); p++ }
        }
        game.write("playerprofile", profile)

        game.save()
        println("[unlock] added to the starting items: $c characters/outfits, $b boards/upgrades, $p profile items")
    }
}

private fun startingList(file: JsonObject, defaults: String, list: String): JsonArray {
    val d = file.getAsJsonObject(defaults) ?: JsonObject().also { file.add(defaults, it) }
    return d.getAsJsonArray(list) ?: JsonArray().also { d.add(list, it) }
}

/**
 * Adds "<id>" for every entry of [entries] and "<id>.<variant>" for each of its [variants] (outfits or upgrades)
 * to the starting list. A variant whose id is [defaultVariant] is the plain "<id>". Returns how many were added.
 */
private fun addAll(file: JsonObject, defaults: String, list: String, entries: JsonObject, variants: String, defaultVariant: String?): Int {
    val starting = startingList(file, defaults, list)
    val present = starting.map { it.asString }.toMutableSet()
    var added = 0
    for ((id, value) in entries.entrySet()) {
        if (present.add(id)) { starting.add(id); added++ }
        for (v in value.asJsonObject.getAsJsonArray(variants) ?: JsonArray()) {
            val variant = v.asJsonObject.get("id").asString
            if (variant == defaultVariant) continue
            if (present.add("$id.$variant")) { starting.add("$id.$variant"); added++ }
        }
    }
    return added
}
