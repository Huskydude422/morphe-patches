package app.subwaysurf.patches.rate

import app.morphe.patcher.patch.rawResourcePatch
import app.subwaysurf.patches.shared.Constants.COMPATIBILITY_SUBWAYSURF
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites

// Every way the "Rate Subway Surfers" popup can be queued (RequirementShouldAskForRating and the popup
// rules) ends in RateAppModel.ShouldAskForRating(runNumber), which now always returns false.
private val SITES = linkedMapOf(
    "3.42.2" to listOf(
        NativeSite("RateAppModel.ShouldAskForRating: never", "083040b91f01016b6c00005408d04039", 0, "e0031f2ac0035fd6"),
    ),
)

@Suppress("unused")
val subwayRemoveRatePrompt = rawResourcePatch(
    name = "Subway Surfers Remove Rate Prompt",
    description = "The game never asks you to rate it.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF)

    execute {
        applyNativeSites(get("lib/arm64-v8a/libil2cpp.so", true), SITES)
    }
}
