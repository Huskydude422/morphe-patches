package app.screw3d.patches.ad

import app.morphe.patcher.patch.rawResourcePatch
import app.screw3d.patches.shared.Constants.COMPATIBILITY_SCREW3D
import app.screw3d.patches.shared.NativeSite
import app.screw3d.patches.shared.applyNativeSites

// No banners or interstitials. The game funnels every ad decision through the "ads removed"
// entitlement, so BaseUserDataManager.get_IsRemoveAds and the ad SDK's AdManager.IsRemoveAdsPurchased
// are forced true, and AdDelegate.IsBannerEnabled / CanShowInterstitial are forced false as a backstop.
// Rewarded videos are left alone, so their opt-in rewards still work.
private val SITES = linkedMapOf(
    "1.5.1" to listOf(
        NativeSite("BaseUserDataManager.get_IsRemoveAds", "fe57bea9f44f01a9158401d0d46b0190", 0, "20008052c0035fd6"),
        NativeSite(
            "Sugar.AdManager.IsRemoveAdsPurchased",
            "fe4fbfa9337201f0680a4b39c8000035c05901b000a842f9aabfed97",
            0,
            "20008052c0035fd6",
        ),
        NativeSite("AdDelegate.IsBannerEnabled", "fe4fbfa9b3900190680a4b39c8000035", 0, "00008052c0035fd6"),
        NativeSite("AdDelegate.CanShowInterstitial", "fe0f1df8f65701a9f44f02a9b6900190", 0, "00008052c0035fd6"),
    ),
)

@Suppress("unused")
val screw3dRemoveAds = rawResourcePatch(
    name = "Screw 3D Remove Ads",
    description = "Removes banner and interstitial ads. Rewarded videos still work, so their rewards remain available.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SCREW3D)

    execute {
        applyNativeSites(get("lib/arm64-v8a/libil2cpp.so", true), SITES)
    }
}
