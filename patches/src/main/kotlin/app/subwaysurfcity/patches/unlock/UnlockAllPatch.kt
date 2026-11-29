package app.subwaysurfcity.patches.unlock

import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.rawResourcePatch
import app.subwaysurf.patches.backport.PatchedApkFiles
import app.subwaysurf.patches.backport.TowerGamedata
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites
import app.subwaysurfcity.patches.offline.subwayCityOfflinePatch
import app.subwaysurfcity.patches.shared.Constants.COMPATIBILITY_SUBWAYSURF_CITY
import app.subwaysurfcity.patches.shared.Constants.LIB

/**
 * Owns every surfer, every surfer skin and every board, on new and existing saves.
 *
 *  - Surfers: surfers.json "unlocked" is set for each surfer. DefaultSurferProfileSanitizer already adds every
 *    surfer flagged that way to the profile each time it loads.
 *  - Skins: DefaultSkinProfileSanitizer adds the default skin of each owned surfer on load; its "is this the
 *    default skin" test is removed so it adds all of them.
 *  - Boards: there is no such sanitizer, so BoardService.IsBoardUnlocked grants a board through
 *    BoardService.SetBoardUnlocked the first time the game asks about it. The code lives in the debug-only
 *    BoardService.InitializeDebugDatalessBoards, whose call is skipped.
 */
private val SITES = linkedMapOf(
    "2.2.1" to listOf(
        NativeSite("DefaultSkinProfileSanitizer.Sanitize: every skin of an owned surfer", "c8feff34750e40f9d50c00b4a80240f9", 0, "1f2003d5"),
        NativeSite("BoardService.Init: skip the debug dataless boards", "61000054e00313aa19090094a00240f9", 0, "03000014"),
        NativeSite("code cave (BoardService.InitializeDebugDatalessBoards)", "ffc305d1fd7b11a9fc6f12a9fa6713a9f85f14a9f65715a9f44f16a914c100f088927639f30300aa2801003720a400d0000847f9c704f69600a400f0008046f9c404f696", 0, "fd7bbea9f35301a9f30300aaf403012a0b000094e0000037e00313aae103142a22008052e3031faa65fcff9720008052f35341a9fd7bc2a8c0035fd6fe57bea914fcff17"),
        NativeSite("BoardService.IsBoardUnlocked -> grant when asked", "fe57bea9f44f01a935c10090a8727639", 0, "dd030014"),
    ),
)

@Suppress("unused")
val subwayCityUnlockAllPatch = rawResourcePatch(
    name = "Subway Surfers City Unlock All",
    description = "Owns every surfer, surfer skin and board, on new and existing saves. Meant for this offline build.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF_CITY)
    dependsOn(subwayCityOfflinePatch)

    val unreleased by booleanOption(
        key = "unreleased",
        default = false,
        title = "Include unreleased surfers",
        description = "Also unlock surfers the gamedata marks as not available yet. Their content may be missing " +
            "from this version, so they can show up broken.",
    )

    execute {
        applyNativeSites(get(LIB, true), SITES)
    }

    finalize {
        val game = TowerGamedata(PatchedApkFiles { path -> get(path, true) })
        val surfers = game.read("surfers")
        var n = 0
        for (s in surfers.getAsJsonArray("surfers")) {
            val o = s.asJsonObject
            if (o.get("available")?.asBoolean == false && unreleased != true) continue
            if (o.get("unlocked")?.asBoolean != true) { o.addProperty("unlocked", true); n++ }
        }
        game.write("surfers", surfers)
        game.save()
        println("[unlock] surfers unlocked by default: $n more")
    }
}
