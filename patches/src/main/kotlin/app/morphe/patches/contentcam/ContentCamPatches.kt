package app.morphe.patches.contentcam

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructionsOrNull
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

/*
 * ContentCam: Dual Camera Video (app.contentcam.android) 2.9.0.
 *
 * License check: the app ships Google's Pairip license client. Pairip's Application.attachBaseContext
 * and LicenseContentProvider.onCreate both call LicenseClient.checkLicense(Context), which asks Play
 * whether this install is licensed and, for a re-signed install, shows "Get this app from Play" and
 * closes the app. checkLicense returns at once, so no check (or trial/paywall hand-off) ever starts.
 * The app's own code never calls Pairip, so nothing else depends on its result.
 *
 * Premium: the billing manager keeps one boolean, "entitled", in the "premium" SharedPreferences and
 * mirrors it into the StateFlow the UI reads. It is loaded in the manager's constructor and only ever
 * written through one setter (called after every Play Billing query or purchase). Both are forced to
 * true, so Premium is on from the first launch and a "no purchase found" query can't turn it off.
 *
 * Rate prompt: after a couple of recordings the app flips a "rating pre-prompt eligible" flag that
 * shows the "Enjoying ContentCam?" card. The method that sets it returns at once.
 *
 * The app ships no ad SDK, so there are no ads to remove.
 */

private const val PAIRIP_LICENSE_CLIENT = "Lcom/pairip/licensecheck/LicenseClient;"
private const val ENTITLED_KEY = "entitled"

internal val CONTENTCAM_COMPATIBILITY = Compatibility(
    name = "ContentCam",
    packageName = "app.contentcam.android",
    apkFileType = ApkFileType.XAPK,
    appIconColor = 0xE53935,
    targets = listOf(AppTarget(version = "2.9.0", versionCode = 25)),
)

/** Pairip's static entry point, called from its Application and its ContentProvider. */
private val PairipCheckLicenseFingerprint = Fingerprint(
    definingClass = PAIRIP_LICENSE_CLIENT,
    name = "checkLicense",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
)

@Suppress("unused")
val contentCamDisableLicenseCheckPatch = bytecodePatch(
    name = "Disable license check",
    description = "Stops the Google Play license check that closes the app when it isn't installed from Play.",
    default = true,
) {
    compatibleWith(CONTENTCAM_COMPATIBILITY)

    execute {
        PairipCheckLicenseFingerprint.method.addInstructions(0, "return-void")
    }
}

/** Billing manager constructor: opens the "premium" prefs and reads "entitled". */
private val BillingManagerInitFingerprint = Fingerprint(
    name = "<init>",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    strings = listOf("ContentCam/Billing", "premium", ENTITLED_KEY),
)

/** setEntitled(Z): the only writer of "entitled". */
private val SetEntitledFingerprint = Fingerprint(
    returnType = "V",
    parameters = listOf("Z"),
    strings = listOf(ENTITLED_KEY),
    custom = { method, _ ->
        method.instructionsOrNull?.any { instruction ->
            val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
            reference?.name == "putBoolean"
        } == true
    },
)

@Suppress("unused")
val contentCamUnlockPremiumPatch = bytecodePatch(
    name = "Unlock premium",
    description = "Unlocks ContentCam Premium.",
    default = true,
) {
    compatibleWith(CONTENTCAM_COMPATIBILITY)
    dependsOn(contentCamDisableLicenseCheckPatch)

    execute {
        // Stored value: const-string vX, "entitled"; invoke-interface getBoolean; move-result vY
        BillingManagerInitFingerprint.method.apply {
            val instructions = instructionsOrNull!!.toList()
            val keyIndex = instructions.indexOfFirst {
                it.opcode == Opcode.CONST_STRING &&
                    ((it as ReferenceInstruction).reference as StringReference).string == ENTITLED_KEY
            }
            val readIndex = (keyIndex + 1..minOf(keyIndex + 3, instructions.lastIndex)).firstOrNull {
                ((instructions[it] as? ReferenceInstruction)?.reference as? MethodReference)?.name == "getBoolean"
            } ?: throw PatchException("Stored premium state read not found")
            val moveResult = instructions[readIndex + 1]
            if (moveResult.opcode != Opcode.MOVE_RESULT) throw PatchException("Unexpected premium read shape")
            val register = (moveResult as OneRegisterInstruction).registerA
            addInstructions(readIndex + 2, "const/16 v$register, 0x1")
        }

        // Every later update (billing queries, purchases) goes through the setter.
        SetEntitledFingerprint.method.addInstructions(0, "const/4 p1, 0x1")
    }
}

/** Sets the "rating pre-prompt eligible" flag that shows the rate card. */
private val RatingPromptEligibleFingerprint = Fingerprint(
    returnType = "V",
    parameters = listOf("Ljava/lang/String;"),
    strings = listOf("rating pre-prompt eligible ("),
)

@Suppress("unused")
val contentCamRemoveRatePromptPatch = bytecodePatch(
    name = "Remove rate prompt",
    description = "The app never asks you to rate it.",
    default = true,
) {
    compatibleWith(CONTENTCAM_COMPATIBILITY)

    execute {
        RatingPromptEligibleFingerprint.method.addInstructions(0, "return-void")
    }
}
