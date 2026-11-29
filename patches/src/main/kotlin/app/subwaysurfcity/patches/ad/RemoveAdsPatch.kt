package app.subwaysurfcity.patches.ad

import app.morphe.patcher.patch.rawResourcePatch
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites
import app.subwaysurfcity.patches.shared.Constants.COMPATIBILITY_SUBWAYSURF_CITY
import app.subwaysurfcity.patches.shared.Constants.LIB

// AdServiceV2.RequestInterstitialAdAsync returns "not shown" straight away and the interstitial checks report
// unavailable. AdServiceV2.Initialize and the preload calls return immediately, so the ad SDK is never started.
// The game has no banner ads.
private val SITES = linkedMapOf(
    "2.2.1" to listOf(
        NativeSite("AdServiceV2.RequestInterstitialAdAsync: never shown", "e0028052e1031faa58200094a0160036", 0, "b8000014"),
        NativeSite("AdServiceV2.CanRequestInterstitialAd", "fe0f1ef8f44f01a9d49d00f0889e5c39", 0, "00008052c0035fd6"),
        NativeSite("AdServiceV2.IsInterstitialReady", "fe0f1ef8f44f01a9d49d00f088965c39", 0, "00008052c0035fd6"),
        NativeSite("AdServiceV2.Initialize: no ad SDK", "fe57bea9f44f01a9f59d0090a85e5c39", 0, "c0035fd6"),
        NativeSite("AdServiceV2.PreloadRewardedAd", "ff8302d1fe3300f9f85f07a9f65708a9f44f09a9f59d0090f78100b0a8665c39", 0, "c0035fd6"),
        NativeSite("AdServiceV2.PreloadInterstitialAd", "ff8302d1fe3300f9f85f07a9f65708a9f44f09a9f59d0090f78100b0a86a5c39", 0, "c0035fd6"),
    ),
)

@Suppress("unused")
val subwayCityRemoveAds = rawResourcePatch(
    name = "Subway Surfers City Remove Ads",
    description = "Removes interstitial ads and never starts the ad SDK. Depends on Instant Rewarded Ads, so rewarded videos are skipped while their rewards are still granted.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF_CITY)
    dependsOn(subwayCityInstantRewardedAds)

    execute {
        applyNativeSites(get(LIB, true), SITES)
    }
}
