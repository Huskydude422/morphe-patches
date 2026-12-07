package app.morphe.patches.livelywallpapers

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch

/*
 * Lively Wallpapers (com.nuko.livewebwallpaper) 5.9.
 *
 * The app's code is not obfuscated. Every VIP check goes through NKWebPlanManager:
 *   isTotalVIPPlan()  = isVIPPlan() || isSubscribedPlan() || isUnlockedPlan()   <- the gate
 *   getCurDisplayPlan() picks forever / subs / local from the same three flags.
 * The flags are SharedPreferences booleans that billing / Firestore sync overwrite, so the
 * getters are patched instead of the stored values.
 *
 * Ads are AdMob app-open + interstitial only, all inside NKGoogleAdMobManager.
 */

private const val PLAN_MANAGER = "Lcom/nuko/livewebwallpaper/bussiness/plan_card/NKWebPlanManager;"
private const val AD_MANAGER = "Lcom/nuko/livewebwallpaper/service/NKGoogleAdMobManager;"
private const val AD_TYPE = "Lcom/nuko/livewebwallpaper/service/NKGoogleAdTypeEnum;"

internal val LIVELY_WALLPAPERS_COMPATIBILITY = Compatibility(
    name = "Lively Wallpapers",
    packageName = "com.nuko.livewebwallpaper",
    apkFileType = ApkFileType.XAPK,
    appIconColor = 0x7C4DFF,
    targets = listOf(AppTarget(version = "5.9", versionCode = 48)),
)

private val IsTotalVipPlanFingerprint = Fingerprint(
    definingClass = PLAN_MANAGER,
    name = "isTotalVIPPlan",
    returnType = "Z",
)

/** "Forever VIP": getCurDisplayPlan() checks it first, so the app shows the lifetime plan. */
private val IsUnlockedPlanFingerprint = Fingerprint(
    definingClass = PLAN_MANAGER,
    name = "isUnlockedPlan",
    returnType = "Z",
)

private val InitializeAdsFingerprint = Fingerprint(
    definingClass = AD_MANAGER,
    name = "initializeSDK",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
)

private val FetchAdFingerprint = Fingerprint(
    definingClass = AD_MANAGER,
    name = "fetchAd",
    returnType = "V",
    parameters = listOf(AD_TYPE),
)

private val ShowAdIfAvailableFingerprint = Fingerprint(
    definingClass = AD_MANAGER,
    name = "showAdIfAvailable",
    returnType = "V",
    parameters = listOf(AD_TYPE),
)

private const val RETURN_TRUE = """
    const/4 v0, 0x1
    return v0
"""

@Suppress("unused")
val livelyWallpapersUnlockVipPatch = bytecodePatch(
    name = "Unlock VIP",
    description = "Unlocks Forever VIP: every VIP wallpaper and setting, no \"Unpaid version\" " +
        "bar. Purchases, restore and exchange codes are not needed.",
    default = true,
) {
    compatibleWith(LIVELY_WALLPAPERS_COMPATIBILITY)

    execute {
        IsTotalVipPlanFingerprint.method.addInstructions(0, RETURN_TRUE)
        IsUnlockedPlanFingerprint.method.addInstructions(0, RETURN_TRUE)
    }
}

@Suppress("unused")
val livelyWallpapersRemoveAdsPatch = bytecodePatch(
    name = "Remove ads",
    description = "Stops AdMob from starting and never loads or shows the app-open and " +
        "interstitial ads.",
    default = true,
) {
    compatibleWith(LIVELY_WALLPAPERS_COMPATIBILITY)

    execute {
        listOf(InitializeAdsFingerprint, FetchAdFingerprint, ShowAdIfAvailableFingerprint).forEach {
            it.method.addInstructions(0, "return-void")
        }
    }
}
