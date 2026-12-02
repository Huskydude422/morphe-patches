package app.morphe.patches.googlephotos

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import com.android.tools.smali.dexlib2.AccessFlags

/** Google Photos build every Photos patch was checked against (arm64-v8a nodpi APK). */
internal const val GOOGLE_PHOTOS_VERSION = "7.81.0.936907539"

internal val GOOGLE_PHOTOS_COMPATIBILITY = Compatibility(
    name = "Google Photos",
    packageName = "com.google.android.apps.photos",
    apkFileType = ApkFileType.APK,
    appIconColor = 0x4285F4,
    targets = listOf(AppTarget(version = GOOGLE_PHOTOS_VERSION, versionCode = 51879994)),
)

/**
 * static int(Context, int) — GoogleApiAvailabilityLight.isGooglePlayServicesAvailable equivalent.
 * Returns a ConnectionResult status code (0 == SUCCESS); the bundled Maps SDK gates map/place
 * initialization on it, so returning 0 keeps "Map"/"Places" working under GmsCore.
 * In 7.81 this is Lbmel;->b(Landroid/content/Context;I)I.
 */
internal val IsGooglePlayServicesAvailableFingerprint = Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "I",
    parameters = listOf("L", "I"),
    strings = listOf(
        "com.google.android.gms.version",
        "com.google.app.id",
    ),
)
