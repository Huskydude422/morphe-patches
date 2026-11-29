package app.attackhole.patches.ad

import app.attackhole.patches.shared.Constants.COMPATIBILITY_ATTACK_HOLE
import app.morphe.patcher.patch.rawResourcePatch
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites

// Interstitials and banners never show: advert.BoughtNoAds reads true, advert.showInterstitial returns at
// once, and HomaBelly's LoadBanner (every overload ends up in the same one) and ShowBanner return at once.
private val SITES = linkedMapOf(
    "1.0.20" to listOf(
        NativeSite("advert.get_BoughtNoAds", "00e44039c0035fd6f75bbda9f55301a9", 0, "20008052c0035fd6"),
        NativeSite("advert.showInterstitial", "f60f1df8f55301a9f37b02a976830090", 0, "c0035fd6"),
        NativeSite("HomaBelly.LoadBanner", "eb2bbb6de923016df75b02a9f55303a9f37b04a9d7e400d0", 0, "c0035fd6"),
        NativeSite("HomaBelly.ShowBanner", "f553bea9f37b01a9d5e400d014d900b0a85a5e39", 0, "c0035fd6"),
    ),
)

@Suppress("unused")
val attackHoleRemoveAds = rawResourcePatch(
    name = "Attack Hole Remove Ads",
    description = "Removes interstitial and banner ads and counts No Ads as bought. Depends on Instant Rewarded Ads, so rewarded videos are skipped while their rewards are still granted.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_ATTACK_HOLE)
    dependsOn(attackHoleInstantRewardedAds)

    execute {
        applyNativeSites(get("lib/arm64-v8a/libil2cpp.so", true), SITES)
    }
}
