package app.subwaysurf.patches.ad

import app.morphe.patcher.patch.rawResourcePatch
import app.subwaysurf.patches.shared.Constants.COMPATIBILITY_SUBWAYSURF
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites

// Interstitials and banners never show: TryShowInterstitial / ShouldShowInterstitial return false, the banner
// Show methods return immediately. Anchors are the first bytes of each method in that version's libil2cpp.so.
private val SITES = linkedMapOf(
    "3.42.2" to listOf(
        NativeSite("InterstitialsHelper.TryShowInterstitial", "ff4301d1fe1300f9f65703a9f44f04a9152b01d0", 0, "00008052c0035fd6"),
        NativeSite("AdPlacementsManager.ShouldShowInterstitial", "ff4301d1e80b00fdfe0f00f9f85f02a9f65703a9f44f04a9d41801b0", 0, "00008052c0035fd6"),
        NativeSite("AdManager.ShowBanner", "ff0301d1fe5702a9f44f03a9b47300b0", 0, "c0035fd6"),
    ),
    "3.72.0" to listOf(
        NativeSite("InterstitialsHelper.TryShowInterstitial", "ff4301d1fe5f02a9f65703a9f44f04a9566e01f0", 0, "00008052c0035fd6"),
        NativeSite("AdPlacementsManager.ShouldShowInterstitial", "ff4301d1e80b00fdfe0f00f9f85f02a9f65703a9f44f04a9145201f0", 0, "00008052c0035fd6"),
        NativeSite("AdPlacementsBannersController.Show", "fe57bea9f44f01a955520190543401d0a8d27c39", 0, "c0035fd6"),
        NativeSite("AdManager.ShowBanner", "ff0301d1fe5702a9f44f03a9548c00d0", 0, "c0035fd6"),
    ),
)

@Suppress("unused")
val subwaySurfersRemoveAds = rawResourcePatch(
    name = "Subway Surfers Remove Ads",
    description = "Removes interstitial and banner ads. Depends on Instant Rewarded Ads, so rewarded videos are skipped while their rewards are still granted.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF)
    dependsOn(subwaySurfersInstantRewardedAds)

    execute {
        applyNativeSites(get("lib/arm64-v8a/libil2cpp.so", true), SITES)
    }
}
