package app.morphe.patches.virtualmaster

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

/**
 * Virtual Master (Android app-cloning / virtual-space app), package com.clone.android.dual.space.
 *
 * Tested against the official 3.2.91 (versionCode 3291) single APK. ROMs (the virtual Android system
 * images) are fetched at runtime; the app is heavily obfuscated (unicode-glyph class/method names and
 * runtime-decrypted strings), so patches here anchor on the few clear-named data-class methods.
 */
internal const val VIRTUAL_MASTER_VERSION = "3.2.91"

internal val VIRTUAL_MASTER_COMPATIBILITY = Compatibility(
    name = "Virtual Master",
    packageName = "com.clone.android.dual.space",
    apkFileType = ApkFileType.APK,
    appIconColor = 0x3D5AFE,
    targets = listOf(
        AppTarget(version = VIRTUAL_MASTER_VERSION, isExperimental = false),
        AppTarget(version = null, isExperimental = false),
    ),
)
