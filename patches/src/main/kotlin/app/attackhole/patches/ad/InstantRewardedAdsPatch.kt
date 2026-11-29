package app.attackhole.patches.ad

import app.attackhole.patches.shared.Constants.COMPATIBILITY_ATTACK_HOLE
import app.morphe.patcher.patch.rawResourcePatch
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites

// advert.showRewardedAd jumps straight to its own "rewarded" handler (which calls GameManager.RVSuccessCallback),
// and the availability checks GameManager.CheckForRvOrHighValueAdAvailable / HomaBelly.IsRewardedVideoAdAvailable
// return true so the ad buttons stay usable without the ad SDK.
private val SITES = linkedMapOf(
    "1.0.20" to listOf(
        NativeSite("advert.showRewardedAd", "f553bea9f37b01a974830090557500b0881e6039", 0, "4a000014"),
        NativeSite("GameManager.CheckForRvOrHighValueAdAvailable", "f40f1ef8f37b01a9f47700f0f36b00d0", 0, "20008052c0035fd6"),
        NativeSite("HomaBelly.IsRewardedVideoAdAvailable", "f553bea9f37b01a9d5e400f014d900d0a84e5e39", 0, "20008052c0035fd6"),
    ),
)

@Suppress("unused")
val attackHoleInstantRewardedAds = rawResourcePatch(
    name = "Attack Hole Instant Rewarded Ads",
    description = "Rewarded ad buttons (extra coins, skins, revives, upgrades) grant their reward immediately without playing a video, and they are always available.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_ATTACK_HOLE)

    execute {
        applyNativeSites(get("lib/arm64-v8a/libil2cpp.so", true), SITES)
    }
}
