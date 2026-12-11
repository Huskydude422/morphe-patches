/*
 * Virtual Master: unlock VIP (best-guess, server-trust approach).
 *
 * VIP gates certain VM features and ad removal. Membership is server-authoritative: the app asks its
 * backend, gets back a MemberStatusResponse(memberStatus, expiresAt), and decides VIP with its own
 * check — roughly:
 *
 *     expiresAt >= <lifetime marker>            // or
 *     (memberStatus equals <VIP value> && expiresAt > now)
 *
 * Crucially the app does NOT verify where that answer came from (no TLS pinning, no response
 * signature), so whatever the response object reports is trusted everywhere. Rather than fake a
 * whole server, this overrides the two getters the check reads:
 *
 *     getExpiresAt()   -> Long.MAX_VALUE   // never expired, and past the lifetime marker
 *     getMemberStatus()-> "vip"            // best guess at the VIP status value
 *
 * The check reads these via the getters (invoke-virtual), and the response object is built by the
 * JSON deserializer whenever the server replies, so forcing the getters makes the app read VIP
 * regardless of the real membership.
 *
 * IMPORTANT — the "vip" string is a GUESS. The real comparison value is XOR-encrypted in the APK and
 * could instead be e.g. "member" / "forever" / "active" (free users are "NORMAL"/"NONE"). If VIP
 * doesn't light up after installing, capture the real value on-device (hook/log
 * MemberStatusResponse.getMemberStatus or the decrypt routine) and change VIP_STATUS_VALUE below.
 * The expiresAt override alone is correct and version-independent; only the string may need changing.
 */
package app.morphe.patches.virtualmaster

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.BytecodePatch
import app.morphe.patcher.patch.bytecodePatch

private const val MEMBER_STATUS_RESPONSE = "Lcom/android/vmapp/billing/MemberStatusResponse;"

// Best guess at the value the app treats as VIP. If wrong, capture the real value on-device.
private const val VIP_STATUS_VALUE = "vip"

private val GetExpiresAtFingerprint = Fingerprint(
    definingClass = MEMBER_STATUS_RESPONSE,
    name = "getExpiresAt",
    returnType = "J",
    parameters = emptyList(),
)

private val GetMemberStatusFingerprint = Fingerprint(
    definingClass = MEMBER_STATUS_RESPONSE,
    name = "getMemberStatus",
    returnType = "Ljava/lang/String;",
    parameters = emptyList(),
)

@Suppress("unused")
val virtualMasterUnlockVipPatch: BytecodePatch = bytecodePatch(
    name = "Unlock VIP (experimental)",
    description = "Makes the app treat the current account as a VIP member (unlocks VIP features and " +
        "removes ads). The VIP status value is a best guess; if it has no effect, the real value " +
        "needs to be captured on-device.",
    default = true,
) {
    compatibleWith(VIRTUAL_MASTER_COMPATIBILITY)

    execute {
        // Never expired, and past the app's far-future "lifetime" marker.
        GetExpiresAtFingerprint.method.addInstructions(
            0,
            """
                const-wide v0, 0x7fffffffffffffffL
                return-wide v0
            """,
        )

        GetMemberStatusFingerprint.method.addInstructions(
            0,
            """
                const-string v0, "$VIP_STATUS_VALUE"
                return-object v0
            """,
        )
    }
}
