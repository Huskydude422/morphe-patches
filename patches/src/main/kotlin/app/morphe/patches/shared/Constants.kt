package app.morphe.patches.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

object Constants {
    val COMPATIBILITY_PINTEREST = Compatibility(
        name = "Pinterest",
        packageName = "com.pinterest",
        apkFileType = ApkFileType.APK,
        appIconColor = 0xE60023, 
        targets = listOf(
            AppTarget(
                version = "14.39.0"
            ),
            AppTarget(
                version = "14.43.0"
            ),
            AppTarget(version = "14.44.0"),
            AppTarget(version = "14.45.0"), AppTarget(version = "14.46.0"), AppTarget(version = "14.47.0"),
        )
    )
}
