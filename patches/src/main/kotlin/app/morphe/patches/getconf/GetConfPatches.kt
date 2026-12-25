package app.morphe.patches.getconf

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.StringReference

/*
 * getConf - Hidden Settings (com.getresistorinfo) 3.7.0.
 *
 * Like the com.ceyhan.sets build, this is a Flutter app whose own logic lives in compiled Dart
 * (libapp.so). Two differences shape what is patchable here:
 *
 *  1. It is wrapped with PairIP's license check, so a re-signed build is killed on launch unless the
 *     check is neutered (see Disable license check).
 *  2. Premium is verified server-side: on a purchase the app calls its own integrity server
 *     (apks.secyukle.com/integrity/v1/billing/verify) and only unlocks when the server returns an
 *     entitlement token. A locally forged Play purchase can't produce a valid token, so the
 *     purchase-injection trick used for com.ceyhan.sets would not unlock Premium here and is not
 *     included. Ads, however, are ordinary client-side AdMob and are fully handled below.
 */

internal val GETCONF_COMPATIBILITY = Compatibility(
    name = "getConf",
    packageName = "com.getresistorinfo",
    apkFileType = ApkFileType.XAPK,
    appIconColor = 0x1B5E20,
    targets = listOf(AppTarget(version = "3.7.0", versionCode = 130)),
)

private const val PAIRIP_LICENSE_CLIENT = "Lcom/pairip/licensecheck/LicenseClient;"

/**
 * PairIP's license entry point, called from its Application/LicenseContentProvider. On a re-signed
 * install it asks Play whether the install is licensed and closes the app when it isn't. Returning
 * at once means no check ever runs. The class name is kept by PairIP, so it is a stable anchor.
 */
private val PairipCheckLicenseFingerprint = Fingerprint(
    definingClass = PAIRIP_LICENSE_CLIENT,
    name = "checkLicense",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
)

@Suppress("unused")
val getConfDisableLicenseCheckPatch = bytecodePatch(
    name = "Disable license check",
    description = "Stops the Google Play license check that closes the app when it isn't installed from Play.",
    default = true,
) {
    compatibleWith(GETCONF_COMPATIBILITY)

    execute {
        PairipCheckLicenseFingerprint.method.addInstructions(0, "return-void")
    }
}


/** google_mobile_ads' MethodChannel handler — the one place every Dart ad load arrives. */
private val MobileAdsMethodCallFingerprint = Fingerprint(
    name = "onMethodCall",
    returnType = "V",
    parameters = listOf("Lio/flutter/plugin/common/MethodCall;", "Lio/flutter/plugin/common/MethodChannel\$Result;"),
    custom = { method, _ ->
        method.implementation?.instructions?.any { instruction ->
            ((instruction as? ReferenceInstruction)?.reference as? StringReference)?.string == "loadInterstitialAd"
        } == true
    },
)

@Suppress("unused")
val getConfRemoveAdsPatch = bytecodePatch(
    name = "Remove ads",
    description = "Stops every AdMob ad (banners, interstitials, rewarded and native ads) from loading.",
    default = true,
) {
    compatibleWith(GETCONF_COMPATIBILITY)

    execute {
        // The handler's registers are high (p0..p2 = this, MethodCall, Result); v0/v1 are locals the
        // original body reassigns from scratch before use, so using them here and falling through is
        // safe. Any "load...Ad" call is answered at once with null — no ad is requested, so nothing
        // loads or shows; every other call (initialize, ...) runs normally.
        MobileAdsMethodCallFingerprint.method.addInstructionsWithLabels(
            0,
            """
                iget-object v0, p1, Lio/flutter/plugin/common/MethodCall;->method:Ljava/lang/String;
                const-string v1, "load"
                invoke-virtual {v0, v1}, Ljava/lang/String;->startsWith(Ljava/lang/String;)Z
                move-result v0
                if-eqz v0, :morphe_not_ad_load
                const/4 v0, 0x0
                invoke-interface {p2, v0}, Lio/flutter/plugin/common/MethodChannel${'$'}Result;->success(Ljava/lang/Object;)V
                return-void
                :morphe_not_ad_load
                nop
            """,
        )
    }
}
