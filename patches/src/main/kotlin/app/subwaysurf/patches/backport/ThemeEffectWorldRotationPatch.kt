package app.subwaysurf.patches.backport

import app.morphe.patcher.patch.rawResourcePatch
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites

// Backported sky effects (the North Pole aurora) turned with the runner on every lane change.
//
// CharacterEffectsController.AddThemeEffects spawns each theme effect under the character's effects root and
// calls Initialize(thatRoot). In 3.42.2, ThemeEffectFollowPlayerZOnly.Initialize then does
// `transform.parent = root`, so the effect inherits the character's rotation. Its UpdateEffect only rewrites
// the world *position* each frame (fixed X/Y, the runner's Z plus an offset), so the aurora stayed in place
// but swung around as the character leaned. 3.72+ no longer parents these effects to the character.
//
// Here Initialize unparents the effect instead (`transform.parent = null`, world position and rotation kept).
// It still follows the run along Z through UpdateEffect and is still destroyed with the theme
// (RemoveOldThemeEffects keeps its own list of the effects it spawned).
private val SITES = linkedMapOf(
    "3.42.2" to listOf(
        // ... mov x1, x20 ; mov x2, xzr ; bl Transform.set_parent  ->  mov x1, xzr
        NativeSite(
            "ThemeEffectFollowPlayerZOnly.Initialize",
            "e00313aae1031faa6006142d62aa00bd2b321094200300b4e10314aae2031faaa7d97894",
            24,
            "e1031faa",
        ),
    ),
)

@Suppress("unused")
val subwayThemeEffectsKeepWorldRotationPatch = rawResourcePatch(
    name = "Subway Surfers Steady Theme Sky Effects",
    description = "Stops sky effects such as the backported North Pole aurora from turning with the runner when " +
        "changing lanes, as in newer versions of the game.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF_3_42_2)

    execute {
        applyNativeSites(get("lib/arm64-v8a/libil2cpp.so", true), SITES)
    }
}
