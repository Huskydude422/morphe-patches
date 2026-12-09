package app.morphe.patches.mgc

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

/*
 * MGC — a modified Google Camera port (package org.codeaurora.snapcam).
 *
 * Tested against MGC 9.6.080 V54 ("snap" build). The APK is protected with Google's Pairip:
 * a Java SignatureCheck plus a native VM (libpairipcore.so) that runs encrypted bytecode read
 * from the APK's own assets. The port's author already disabled Pairip's startup VM program and
 * re-signed the APK, and libpairipcore does no signature check of its own, so the VM keeps working
 * after re-signing — the only thing that breaks a re-signed build is the Java SignatureCheck.
 *
 * The patches here target normal Java methods and the manifest only; they never touch the
 * VM-backed method stubs, so the native camera pipeline is unaffected.
 */
internal val MGC_COMPATIBILITY = Compatibility(
    name = "MGC (Google Camera port)",
    packageName = "org.codeaurora.snapcam",
    apkFileType = ApkFileType.APK,
    appIconColor = 0x4285F4,
    // The port's versionName is long and build-specific; match any version by structure.
    targets = listOf(AppTarget(version = null, isExperimental = false)),
)
