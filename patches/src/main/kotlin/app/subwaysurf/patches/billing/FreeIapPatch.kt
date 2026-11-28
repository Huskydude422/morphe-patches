package app.subwaysurf.patches.billing

import app.morphe.patcher.patch.rawResourcePatch
import app.subwaysurf.patches.shared.Constants.COMPATIBILITY_SUBWAYSURF
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites

// Store purchases never reach Google Play: PurchasingManager.InitiatePurchase always takes its "product
// unavailable" path, and the purchase result in PromotionsProcessor.PurchaseWithIAP is treated as granted.
// 3.72.0 also lets OffersPanel.DoPurchase continue when no store product is known (3.42.2 has no such check).
private val SITES = linkedMapOf(
    "3.42.2" to listOf(
        NativeSite("PurchaseWithIAP: skip the error result", "881240b91f090071402600541f110071", 8, "1f2003d5"),
        NativeSite("PurchaseWithIAP: treat the result as granted", "002100541f150071812b0054763700b4", 8, "e1ffff17"),
        NativeSite("PurchasingManager.InitiatePurchase: no billing sheet", "68824039c8030034b50a40f9550b00b4", 4, "1e000014"),
    ),
    "3.72.0" to listOf(
        NativeSite("PurchaseWithIAP: skip the error result", "881240b91f090071c02500541f110071", 8, "1f2003d5"),
        NativeSite("PurchaseWithIAP: treat the result as granted", "802000541f150071012b0054763700b4", 8, "caffff17"),
        NativeSite("PurchasingManager.InitiatePurchase: no billing sheet", "68824039c8030034b50a40f9550b00b4", 4, "1e000014"),
        NativeSite("OffersPanel.DoPurchase: continue without a store product", "800700b4080c40f9480700b4801640f9", 0, "600900b4"),
    ),
)

@Suppress("unused")
val subwaySurfersFreeIapPatch = rawResourcePatch(
    name = "Subway Surfers Free IAP",
    description = "Coins, keys and shop items are granted instantly and free without Google Play billing.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF)

    execute {
        applyNativeSites(get("lib/arm64-v8a/libil2cpp.so", true), SITES)
    }
}
