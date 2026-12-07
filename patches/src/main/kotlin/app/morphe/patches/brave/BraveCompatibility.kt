package app.morphe.patches.brave

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

/**
 * Latest Brave Beta every Brave patch was checked against (APKM: base + chrome splits).
 * Only a recommendation: the patches find their targets by structure, not by version.
 */
internal const val BRAVE_BETA_VERSION = "1.102.61"

/**
 * Brave Beta, any version. The tested version is listed first so it is the one suggested;
 * the null target lets every other version be patched too.
 */
internal fun braveBetaCompatibility() = Compatibility(
    name = "Brave Beta",
    packageName = "com.brave.browser_beta",
    apkFileType = ApkFileType.APKM,
    appIconColor = 0xFF4500,
    targets = listOf(
        AppTarget(version = BRAVE_BETA_VERSION, isExperimental = false),
        AppTarget(version = null, isExperimental = false),
    ),
)
