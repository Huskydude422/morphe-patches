package app.subwaysurf.patches.ad

import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.rawResourcePatch
import app.subwaysurf.patches.shared.Constants.COMPATIBILITY_SUBWAYSURF
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites

// The flashing "GET" button that pops up mid-run (score multiplier, coin doubler, shield, ...) is the in-run bonus
// offer, run by MainInRunBonusOfferSystem. Its offer object (ResolvedInRunBonusOffer: Data@0x10, State@0x18,
// DefaultActivation@0x1c) goes 2 ready -> 4 button shown -> (tap GET, popup pauses the run) 5 accepted ->
// ActivateBonusOffer -> 6 active -> 7 cooldown. Tapping the popup's free button passes DefaultActivation = true,
// the paid / ad button false.
//
// Remove (default): InRunBonusOfferManager.CanUse, which decides once per run whether offers can appear at all,
// always answers false, so the offer system never prepares and no GET button is shown.
//
// Auto-apply: offers keep being picked as normal, but where UpdateReadyForAccessState would raise
// OnShowBonusOfferAccess (show the button) and enter state 4, it now sets State = 5 and DefaultActivation = true,
// exactly as tapping the popup's free option does, and calls ActivateBonusOffer directly. No button, no popup, no
// pause or countdown; the bonus starts at once, with its normal duration, HUD timer and cooldown.
private val REMOVE = linkedMapOf(
    "3.42.2" to listOf(
        NativeSite("InRunBonusOfferManager.CanUse", "fe57bea9f44f01a9150e01f0a8ae6939", 0, "00008052c0035fd6"),
    ),
)

private val AUTO_APPLY = linkedMapOf(
    "3.42.2" to listOf(
        // ... ldr x1, [x20, #0x10] ; ... ; mov x0, x19 ; bl UpdateBonusOfferViewCount | then the 26 instructions
        // that raise OnShowBonusOfferAccess, log the view and set State = 4, replaced by:
        //   ldr x8, [x19, #0x30] ; cbz x8, <NRE> ; mov x9, #5 ; movk x9, #1, lsl #32 ; str x9, [x8, #0x18]
        //   mov x0, x19 ; ldp x20, x19, [sp, #0x10] ; ldp x30, x21, [sp], #0x20 ; b ActivateBonusOffer ; nop x17
        NativeSite(
            "MainInRunBonusOfferSystem.UpdateReadyForAccessState",
            "810a40f9950501f0b51646f9e00313aa1c000094",
            20,
            "681a40f9280300b4a90080d22900c0f2090d00f9e00313aaf44f41a9fe57c2a89b020014" +
                "1f2003d5".repeat(17),
        ),
    ),
)

@Suppress("unused")
val subwaySurfersRemoveInRunBonusOffers = rawResourcePatch(
    name = "Subway Surfers Remove In-Run Bonus Offers",
    description = "Removes the flashing \"GET\" bonus offer buttons (score multiplier, coin doubler, shield, ...) " +
        "that pop up during runs. Optionally applies the offered bonus automatically instead, without pausing.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF)

    val autoApply by booleanOption(
        key = "autoApply",
        default = false,
        title = "Apply the bonus automatically",
        description = "Instead of removing the offers, give the offered bonus (the free version) as soon as it " +
            "would have appeared, with no button, popup or pause.",
    )

    execute {
        applyNativeSites(get("lib/arm64-v8a/libil2cpp.so", true), if (autoApply == true) AUTO_APPLY else REMOVE)
    }
}
