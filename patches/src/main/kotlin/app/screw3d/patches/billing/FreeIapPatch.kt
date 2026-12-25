package app.screw3d.patches.billing

import app.morphe.patcher.patch.rawResourcePatch
import app.screw3d.patches.shared.Constants.COMPATIBILITY_SCREW3D
import app.screw3d.patches.shared.NativeSite
import app.screw3d.patches.shared.applyNativeSites

// Marks every in-app product as already owned: BaseIapManager.IsPurchased (per product) and
// IsAnyPurchased both return true. This unlocks the ownable, non-consumable store content for free —
// the remove-ads bundle, pass/VIP bundles, cosmetics and other one-time unlocks — and makes the app
// treat you as an owning user. Consumable packs (coins, boosters) are granted-then-consumed rather
// than tracked as "purchased", so this does not mint those; use the in-game reward sources for them.
private val SITES = linkedMapOf(
    "1.5.1" to listOf(
        NativeSite("BaseIapManager.IsPurchased", "fe0f1ef8f44f01a9b48501f088ba4b39", 0, "20008052c0035fd6"),
        NativeSite("BaseIapManager.IsAnyPurchased", "fe57bea9f44f01a9b48501d088fe6c39", 0, "20008052c0035fd6"),
    ),
)

@Suppress("unused")
val screw3dFreeIap = rawResourcePatch(
    name = "Screw 3D Free IAP",
    description = "Unlocks purchasable content (remove-ads, VIP/pass bundles, cosmetics and other one-time unlocks) without paying.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SCREW3D)

    execute {
        applyNativeSites(get("lib/arm64-v8a/libil2cpp.so", true), SITES)
    }
}
