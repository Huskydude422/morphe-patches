package app.morphe.patches.hiddensettings

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructionsOrNull
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

/*
 * Hidden Settings (com.ceyhan.sets) 7.50.
 *
 * A Flutter app: all of its own logic (PurchaseManager, isPremium, the interstitials) is AOT-compiled
 * Dart in libapp.so, so it is patched where it meets the Java side instead.
 *
 * Premium is a Google Play purchase ("hidden_settings_ad_removal_id", plus the "access_premium_sub"
 * subscription). The Dart PurchaseManager learns what you own through the in_app_purchase plugin,
 * whose Java half turns every Play Purchase list into Pigeon messages in one static translator
 * (fromPurchasesList). Appending a purchased, acknowledged purchase of both products there makes
 * every "query past purchases" / restore report Premium owned, so the app unlocks Premium and drops
 * its ads itself ("Interstitial no longer needed for premium user").
 *
 * Ads are AdMob through the google_mobile_ads plugin. Its Java method-channel handler is the one
 * place every Dart ad load (banner, interstitial, rewarded, native, app open, ...) arrives as a
 * "load...Ad" call; answering those at once with no ad means none is ever requested or shown.
 */

internal val HIDDEN_SETTINGS_COMPATIBILITY = Compatibility(
    name = "Hidden Settings",
    packageName = "com.ceyhan.sets",
    apkFileType = ApkFileType.APKM,
    appIconColor = 0x989CA8,
    targets = listOf(AppTarget(version = "7.50", versionCode = 1021751)),
)

private const val PURCHASE = "Lcom/android/billingclient/api/Purchase;"

private val PREMIUM_PRODUCTS = listOf("hidden_settings_ad_removal_id", "access_premium_sub")

private fun Method.constStrings(): List<String> =
    implementation?.instructions?.mapNotNull { instruction ->
        ((instruction as? ReferenceInstruction)?.reference as? StringReference)?.string
    } ?: emptyList()

/**
 * in_app_purchase_android's `fromPurchasesList(List<Purchase>): List<PlatformPurchase>` — the only
 * static List -> List method that reads the Purchase JSON keys "obfuscatedAccountId" and
 * "pendingPurchaseUpdate".
 */
private val FromPurchasesListFingerprint = Fingerprint(
    returnType = "Ljava/util/List;",
    parameters = listOf("Ljava/util/List;"),
    custom = { method, _ ->
        AccessFlags.STATIC.isSet(method.accessFlags) &&
            method.constStrings().let { "obfuscatedAccountId" in it && "pendingPurchaseUpdate" in it }
    },
)

@Suppress("unused")
val hiddenSettingsUnlockPremiumPatch = bytecodePatch(
    name = "Unlock Premium",
    description = "Unlocks Premium (and with it, no ads) without a purchase.",
    default = true,
) {
    compatibleWith(HIDDEN_SETTINGS_COMPATIBILITY)

    execute {
        val products = PREMIUM_PRODUCTS.joinToString(",") { "\\\"$it\\\"" }
        val json = "{" +
            "\\\"orderId\\\":\\\"GPA.0000-0000-0000-00000\\\"," +
            "\\\"packageName\\\":\\\"com.ceyhan.sets\\\"," +
            "\\\"productId\\\":\\\"${PREMIUM_PRODUCTS.first()}\\\"," +
            "\\\"productIds\\\":[$products]," +
            "\\\"purchaseTime\\\":1735689600000," +
            "\\\"purchaseState\\\":0," +
            "\\\"purchaseToken\\\":\\\"morphe.premium\\\"," +
            "\\\"quantity\\\":1," +
            "\\\"autoRenewing\\\":true," +
            "\\\"acknowledged\\\":true" +
            "}"

        // Static method: p0 is the incoming list; every local is free at index 0. The list may be
        // null or immutable, so it is copied before the owned purchase is added.
        FromPurchasesListFingerprint.method.addInstructions(
            0,
            """
                move-object/from16 v0, p0
                if-nez v0, :morphe_have_list
                sget-object v0, Ljava/util/Collections;->EMPTY_LIST:Ljava/util/List;
                :morphe_have_list
                new-instance v1, Ljava/util/ArrayList;
                invoke-direct {v1, v0}, Ljava/util/ArrayList;-><init>(Ljava/util/Collection;)V
                new-instance v2, $PURCHASE
                const-string v3, "$json"
                const-string v4, ""
                invoke-direct {v2, v3, v4}, $PURCHASE-><init>(Ljava/lang/String;Ljava/lang/String;)V
                invoke-virtual {v1, v2}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z
                move-object/from16 p0, v1
            """,
        )
    }
}

/** google_mobile_ads' `onMethodCall(MethodCall, Result)`, the plugin's whole method channel. */
private val MobileAdsMethodCallFingerprint = Fingerprint(
    name = "onMethodCall",
    returnType = "V",
    custom = { method, _ ->
        method.parameterTypes.size == 2 &&
            method.constStrings().let { "loadInterstitialAd" in it && "MobileAds#initialize" in it }
    },
)

@Suppress("unused")
val hiddenSettingsRemoveAdsPatch = bytecodePatch(
    name = "Remove ads",
    description = "Stops every AdMob ad (banners, interstitials, rewarded and native ads) from loading.",
    default = true,
) {
    compatibleWith(HIDDEN_SETTINGS_COMPATIBILITY)

    execute {
        val method = MobileAdsMethodCallFingerprint.method
        val callType = method.parameterTypes[0].toString()
        val resultType = method.parameterTypes[1].toString()

        // MethodCall.method: the String field of the MethodCall the handler switches on.
        val methodField = method.instructionsOrNull.orEmpty().firstNotNullOfOrNull { instruction ->
            if (instruction.opcode != Opcode.IGET_OBJECT) {
                null
            } else {
                ((instruction as ReferenceInstruction).reference as? FieldReference)
                    ?.takeIf { it.definingClass == callType && it.type == "Ljava/lang/String;" }
            }
        } ?: throw PatchException("Could not find MethodCall.method")

        // Result.success(Object): the interface's only (Object)V method.
        val success = classDefByOrNull(resultType)?.methods?.singleOrNull { candidate ->
            candidate.returnType == "V" &&
                candidate.parameterTypes.map { it.toString() } == listOf("Ljava/lang/Object;")
        } ?: throw PatchException("Could not find MethodChannel.Result.success")

        // Any "load...Ad" call is answered at once with nothing; no ad is requested, so no
        // "loaded" event ever reaches Dart and nothing is shown. Other calls (initialize, ...) run.
        method.addInstructions(
            0,
            """
                move-object/from16 v0, p1
                iget-object v0, v0, $callType->${methodField.name}:Ljava/lang/String;
                const-string v1, "load"
                invoke-virtual {v0, v1}, Ljava/lang/String;->startsWith(Ljava/lang/String;)Z
                move-result v0
                if-eqz v0, :morphe_not_ad_load
                move-object/from16 v1, p2
                const/4 v0, 0x0
                invoke-interface {v1, v0}, $resultType->${success.name}(Ljava/lang/Object;)V
                return-void
                :morphe_not_ad_load
                nop
            """,
        )
    }
}
