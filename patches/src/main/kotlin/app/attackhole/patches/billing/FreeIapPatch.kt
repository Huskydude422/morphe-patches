package app.attackhole.patches.billing

import app.attackhole.patches.shared.Constants.COMPATIBILITY_ATTACK_HOLE
import app.morphe.patcher.patch.rawResourcePatch
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites

// The HomaBelly store never talks to RevenueCat / Google Play: every RevenueCatStoreImp method jumps to its
// NoopStoreImpl counterpart (same interface, same event fields), which builds the products from the built-in
// catalog and reports each purchase as successful right away. HomaStore.Initialize also stops treating the
// device as offline, and ValidateNetworkReachability always passes, so purchases go ahead without internet.
private val SITES = linkedMapOf(
    "1.0.20" to listOf(
        NativeSite("HomaStore.Initialize: treat the device as online", "f303002a09e140b9a9030034f3030034", 0, "33008052"),
        NativeSite("HomaStore.ValidateNetworkReachability", "f553bea9f37b01a9f5e300f0a8b66339", 0, "20008052c0035fd6"),
        NativeSite("RevenueCatStoreImp..ctor -> NoopStoreImpl", "f60f1df8f55301a9f37b02a9b5dd00d016d00090", 0, "1dfdff17"),
        NativeSite("RevenueCatStoreImp.Initialize -> NoopStoreImpl", "f75bbda9f55301a9f37b02a9b5dd00d0", 0, "8ffbff17"),
        NativeSite("RevenueCatStoreImp.SetDebugEnabled -> NoopStoreImpl", "f60f1df8f55301a9f37b02a9b5dd00d016d000f0", 0, "06fcff17"),
        NativeSite("RevenueCatStoreImp.PurchaseProduct -> NoopStoreImpl", "f80f1cf8f75b01a9f55302a9f37b03a9b4dd00d0", 0, "56fbff17"),
        NativeSite("RevenueCatStoreImp.UpdateSubscription -> NoopStoreImpl", "f963bca9f75b01a9f55302a9f37b03a9b7dd00b0", 0, "e9f9ff17"),
        NativeSite("RevenueCatStoreImp.RestorePurchases -> NoopStoreImpl", "f553bea9f37b01a9b4dd00b0f5d00090", 0, "caf9ff17"),
        NativeSite("RevenueCatStoreImp.GetProducts -> NoopStoreImpl", "003840f9c0035fd6ff0303d1f84300f9", 0, "c4f7ff17"),
        NativeSite("RevenueCatStoreImp.GetProduct -> NoopStoreImpl", "ff4302d1f75b06a9f55307a9f37b08a9b5dd00b0", 0, "11f9ff17"),
        NativeSite("RevenueCatStoreImp.AddDynamicProductsToCatalog -> NoopStoreImpl", "ff0303d1f84300f9f75b09a9f5530aa9f37b0ba9b5dd00b0", 0, "20f7ff17"),
    ),
)

@Suppress("unused")
val attackHoleFreeIap = rawResourcePatch(
    name = "Attack Hole Free IAP",
    description = "Shop purchases (gem and coin packs, starter packs, No Ads, VIP) are granted instantly and free without Google Play billing, also when offline.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_ATTACK_HOLE)

    execute {
        applyNativeSites(get("lib/arm64-v8a/libil2cpp.so", true), SITES)
    }
}
