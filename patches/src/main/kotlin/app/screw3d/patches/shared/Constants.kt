package app.screw3d.patches.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

/*
 * Screw 3D - Nuts & Bolts (com.screw3d.match.nuts.bolts.pin.jam.away.puzzle) 1.5.1.
 *
 * A Unity IL2CPP game (AppLovin MAX mediation, Firebase/AppsFlyer). All of its own logic lives in
 * lib/arm64-v8a/libil2cpp.so, so every patch here is a native byte edit applied via NativeSite:
 * each site's anchor is the first bytes of a target method in this version's libil2cpp.so, verified
 * to occur exactly once, and the replacement rewrites the method entry to a constant boolean return
 * (mov w0,#1; ret = 0x200080 52c0035fd6 for true; mov w0,#0; ret = 0x00008052c0035fd6 for false).
 */
object Constants {
    val COMPATIBILITY_SCREW3D = Compatibility(
        name = "Screw 3D",
        packageName = "com.screw3d.match.nuts.bolts.pin.jam.away.puzzle",
        apkFileType = ApkFileType.XAPK,
        appIconColor = 0xB0BEC5,
        targets = listOf(AppTarget(version = "1.5.1", versionCode = 75)),
    )
}
