package app.attackhole.patches.unlock

import app.attackhole.patches.shared.Constants.COMPATIBILITY_ATTACK_HOLE
import app.morphe.patcher.patch.rawResourcePatch
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites

// SubscriptionManager.IsVip / CheckSubscription always store "subscribed" into _isSubscriptionValid and
// GameManager.isVip instead of reading the VIP product's subscription info, so VIP is always active (VIP-only
// skins unlock, the VIP button hides, and interstitials are skipped as they are for VIP players).
private val SITES = linkedMapOf(
    "1.0.20" to listOf(
        NativeSite("SubscriptionManager.IsVip", "940100b4e00314aae1031faa0935bd97600100b4", 0, "2800805268a20139b50100b4a822033905000014"),
        NativeSite("SubscriptionManager.CheckSubscription", "350300b4e00315aae1031faad634bd97400400b4", 0, "2800805268a20139940400b48822033905000014"),
    ),
)

@Suppress("unused")
val attackHoleVip = rawResourcePatch(
    name = "Attack Hole VIP",
    description = "Makes the VIP subscription always active, with its VIP-only skins and perks.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_ATTACK_HOLE)

    execute {
        applyNativeSites(get("lib/arm64-v8a/libil2cpp.so", true), SITES)
    }
}
