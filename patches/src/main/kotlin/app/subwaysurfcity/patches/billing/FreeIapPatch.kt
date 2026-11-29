package app.subwaysurfcity.patches.billing

import app.morphe.patcher.patch.rawResourcePatch
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites
import app.subwaysurfcity.patches.shared.Constants.COMPATIBILITY_SUBWAYSURF_CITY
import app.subwaysurfcity.patches.shared.Constants.LIB

// IAPPurchaseFlow.RunPurchaseFlow returns PurchaseStatus.Success (1) before it checks the connection or opens
// the Google Play sheet. PurchaseService.PurchaseAsync then claims the product like after a real purchase.
private val SITES = linkedMapOf(
    "2.2.1" to listOf(
        NativeSite("IAPPurchaseFlow.RunPurchaseFlow: purchase succeeds without Google Play", "741500b4950a40f9551500b48a8400b0", 0, "3400805265000014"),
    ),
)

@Suppress("unused")
val subwayCityFreeIapPatch = rawResourcePatch(
    name = "Subway Surfers City Free IAP",
    description = "Real-money shop items are granted instantly and free without Google Play billing.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF_CITY)

    execute {
        applyNativeSites(get(LIB, true), SITES)
    }
}
