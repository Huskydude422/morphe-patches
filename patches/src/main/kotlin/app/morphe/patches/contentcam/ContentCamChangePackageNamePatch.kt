package app.morphe.patches.contentcam

import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.patch.stringOption
import org.w3c.dom.Element

/*
 * Changes ContentCam's package name so it installs as a separate app (default "com.xiaomi.runin").
 *
 * The package name only appears in the manifest: the package attribute, the app's own
 * DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION, and the FileProvider / androidx-startup authorities.
 * The code builds its FileProvider authority from getPackageName() at runtime, so it follows the
 * new name by itself. The only other copies are the Play Store links (rate / subscription pages),
 * which are left pointing at the real ContentCam listing.
 *
 * Component class names (com.jimmyyip.contentcam.*) are fully qualified and are not touched.
 */

private const val ORIGINAL_PACKAGE_NAME = "app.contentcam.android"

@Suppress("unused")
val contentCamChangePackageNamePatch = resourcePatch(
    name = "Change package name",
    description = "Changes ContentCam's package name (default com.xiaomi.runin) so it installs as a separate app.",
    default = false,
) {
    compatibleWith(CONTENTCAM_COMPATIBILITY)
    // A renamed install can never pass the Play license check.
    dependsOn(contentCamDisableLicenseCheckPatch)

    val packageNameOption by stringOption(
        key = "packageName",
        default = "com.xiaomi.runin",
        title = "Package name",
        description = "The new package name for ContentCam.",
        required = true,
    )

    execute {
        val newPackageName = packageNameOption?.trim().orEmpty()
        require(newPackageName.matches(Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$"))) {
            "Invalid package name: $newPackageName"
        }

        document("AndroidManifest.xml").use { document ->
            val elements = document.getElementsByTagName("*")
            for (i in 0 until elements.length) {
                val element = elements.item(i) as? Element ?: continue
                val attributes = element.attributes
                for (j in 0 until attributes.length) {
                    val attribute = attributes.item(j)
                    val value = attribute.nodeValue ?: continue
                    val renamed = renamePackage(value, newPackageName)
                    if (renamed != value) attribute.nodeValue = renamed
                }
            }
        }
    }
}

/**
 * Replaces the package name when it is the whole value or the prefix of a dotted name
 * ("app.contentcam.android.fileprovider"); authorities lists are ';'-separated.
 */
private fun renamePackage(value: String, newPackageName: String): String =
    value.split(';').joinToString(";") { part ->
        when {
            part == ORIGINAL_PACKAGE_NAME -> newPackageName
            part.startsWith("$ORIGINAL_PACKAGE_NAME.") ->
                newPackageName + part.removePrefix(ORIGINAL_PACKAGE_NAME)
            else -> part
        }
    }
