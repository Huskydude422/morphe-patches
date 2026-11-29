package app.subwaysurfcity.patches.ad

import app.morphe.patcher.patch.rawResourcePatch
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites
import app.subwaysurfcity.patches.shared.Constants.COMPATIBILITY_SUBWAYSURF_CITY
import app.subwaysurfcity.patches.shared.Constants.LIB

// AdServiceV2.RequestRewardedVideoAdAsync completes at once with "watched" (true) instead of checking the network,
// the ad caps and playing a video; the rewarded-ad availability checks report ready. NullAdService (used where the
// ad SDK is not set up) answers the same way.
private val SITES = linkedMapOf(
    "2.2.1" to listOf(
        NativeSite("AdServiceV2.RequestRewardedVideoAdAsync: rewarded at once", "d44300b4953240f9b54300b4ea800090", 0, "34008052a9010014"),
        NativeSite("AdServiceV2.CanRequestRewardedAd", "fe57bea9f44f01a9d59d00f0747f00d0", 0, "20008052c0035fd6"),
        NativeSite("AdServiceV2.IsRewardedVideoReady", "fe57bea9f44f01a9d49d00f0757f00d0", 0, "20008052c0035fd6"),
        NativeSite("NullAdService.CanRequestRewardedAd", "e0031f2ac0035fd6fe0f1ef8f44f01a9f49d00b0", 0, "20008052"),
        NativeSite("NullAdService.RequestRewardedVideoAdAsync: result true", "e0031f2afe0742f831771d17c0035fd6", 0, "20008052"),
    ),
)

@Suppress("unused")
val subwayCityInstantRewardedAds = rawResourcePatch(
    name = "Subway Surfers City Instant Rewarded Ads",
    description = "Rewarded ad buttons grant their reward immediately without playing a video or needing a connection. Interstitial ads are untouched.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF_CITY)

    execute {
        applyNativeSites(get(LIB, true), SITES)
    }
}
