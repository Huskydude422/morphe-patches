package app.morphe.patches.brave

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

/** Latest Brave Beta every Brave patch was checked against (arm64-v8a universal APK). */
internal const val BRAVE_BETA_VERSION = "1.101.58"

/** Brave Beta ships as a single universal APK on the usual mirrors. */
internal fun braveBetaCompatibility() = Compatibility(
    name = "Brave Beta",
    packageName = "com.brave.browser_beta",
    apkFileType = ApkFileType.APK,
    appIconColor = 0xFF4500,
    targets = listOf(AppTarget(version = BRAVE_BETA_VERSION, isExperimental = false)),
)
