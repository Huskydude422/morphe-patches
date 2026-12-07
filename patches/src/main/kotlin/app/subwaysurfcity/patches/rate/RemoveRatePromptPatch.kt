package app.subwaysurfcity.patches.rate

import app.morphe.patcher.patch.rawResourcePatch
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites
import app.subwaysurfcity.patches.shared.Constants.COMPATIBILITY_SUBWAYSURF_CITY
import app.subwaysurfcity.patches.shared.Constants.LIB

// ScreenMainPresenter.ShowRateUsPopupAsync first checks the rate-us feature flag and, if it is off, finishes
// without showing anything. The "flag off" branch (tbz w0, #0, done) is made unconditional (b done), so the
// task always completes at once and the "Rate us" popup is never opened.
private val SITES = linkedMapOf(
    "2.2.1" to listOf(
        NativeSite("ShowRateUsPopupAsync: always skip the popup", "00058052e1031faa3be20c94e00d0036", 12, "6f000014"),
    ),
)

@Suppress("unused")
val subwayCityRemoveRatePrompt = rawResourcePatch(
    name = "Subway Surfers City Remove Rate Prompt",
    description = "The game never asks you to rate it.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF_CITY)

    execute {
        applyNativeSites(get(LIB, true), SITES)
    }
}
