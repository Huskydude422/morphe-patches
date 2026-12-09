/*
 * MGC (Google Camera port) patches.
 *
 * What this build actually contains, after a full static analysis of MGC 9.6.080 V54:
 *   - No ad SDK, no ad URLs, no WebView ads, and no premium / VIP tier. Every network URL in the
 *     app is legitimate Google/Adobe metadata; the injected classes are a crash-logger, settings
 *     extensions and Pairip string/signature obfuscation — nothing serves ads or gates features.
 *   - So there is nothing to "block ads" or "unlock premium" on; those systems do not exist here.
 *   - The only startup dialogs are Google Camera's own (the "base APK only" exit guard and the
 *     education tooltips). Any first-run nag text is decrypted at runtime by native code, so it
 *     cannot be pinned statically and is not safe to blind-patch in the camera's critical path.
 *
 * The one patch that genuinely matters for a re-signed MGC is bypassing Pairip's Java signature
 * check, which otherwise crashes the app on launch once Morphe re-signs it.
 */
package app.morphe.patches.mgc

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.BytecodePatch
import app.morphe.patcher.patch.bytecodePatch

private const val PAIRIP_SIGNATURE_CHECK = "Lcom/pairip/signaturecheck/SignatureCheck;"
private const val PAIRIP_SIGNATURE_CHECK_ALT = "Lcom/pairip/SignatureCheck;"

/**
 * Pairip's integrity guard. It SHA-256s the APK signing certificate and throws
 * SignatureTamperedException when it does not match the baked-in value, which happens as soon as
 * the app is re-signed. Pairip relocates the class between builds (com.pairip.SignatureCheck vs
 * com.pairip.signaturecheck.SignatureCheck), so match on the method shape and its throw type
 * rather than pinning the class name.
 */
private val VerifyIntegrityFingerprint = Fingerprint(
    name = "verifyIntegrity",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    custom = { method, classDef ->
        classDef.type == PAIRIP_SIGNATURE_CHECK ||
            classDef.type == PAIRIP_SIGNATURE_CHECK_ALT ||
            classDef.type.startsWith("Lcom/pairip/") && classDef.type.endsWith("SignatureCheck;")
    },
)

@Suppress("unused")
val mgcBypassSignatureCheckPatch: BytecodePatch = bytecodePatch(
    name = "Bypass signature verification",
    description = "Stops the Pairip signature check from closing the app after it is re-signed. " +
        "Required for any patched MGC build to launch.",
    default = true,
) {
    compatibleWith(MGC_COMPATIBILITY)

    execute {
        VerifyIntegrityFingerprint.method.addInstructions(0, "return-void")
    }
}
