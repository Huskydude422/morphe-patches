package app.screw3d.patches.pass

import app.morphe.patcher.patch.rawResourcePatch
import app.screw3d.patches.shared.Constants.COMPATIBILITY_SCREW3D
import app.screw3d.patches.shared.NativeSite
import app.screw3d.patches.shared.applyNativeSites

// VIP / season pass. BasePassManager.IsVip is the single gate every pass reward and VIP perk checks;
// forcing it true marks the pass as owned so the premium pass track and its perks unlock.
private val SITES = linkedMapOf(
    "1.5.1" to listOf(
        NativeSite("BasePassManager.IsVip", "082440f9a80000b4087140391f010071", 0, "20008052c0035fd6"),
    ),
)

@Suppress("unused")
val screw3dVip = rawResourcePatch(
    name = "Screw 3D VIP",
    description = "Unlocks the VIP / premium season pass and its perks without a purchase.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SCREW3D)

    execute {
        applyNativeSites(get("lib/arm64-v8a/libil2cpp.so", true), SITES)
    }
}
