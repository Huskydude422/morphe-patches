/*
 * MGC: change package name (default "com.xiaomi.factory.mmi") so it installs alongside any other
 * camera app.
 *
 * The package name lives only in the manifest: the package attribute, the app's own
 * DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION, and the provider / startup authorities prefixed with
 * org.codeaurora.snapcam (fileprovider, DebugContentProvider, DbDebugDumper, MetricsProvider,
 * androidx-startup, and the bare org.codeaurora.snapcam search-indexables authority). Component
 * class names are fully qualified (com.google.android.apps.camera.*) and are left untouched, as are
 * authorities that do not start with the old package (e.g. the SpecialTypesProvider).
 *
 * Pairip's VM reads the APK by file path, not by package name, so renaming does not disturb it; the
 * Java signature check uses getPackageName() but is bypassed by the signature patch this depends on.
 */
package app.morphe.patches.mgc

import app.morphe.patcher.patch.ResourcePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.patch.stringOption
import org.w3c.dom.Element

private const val ORIGINAL_PACKAGE_NAME = "org.codeaurora.snapcam"

@Suppress("unused")
val mgcChangePackageNamePatch: ResourcePatch = resourcePatch(
    name = "Change package name",
    description = "Changes MGC's package name (default com.xiaomi.factory.mmi) so it installs as a separate app.",
    default = false,
) {
    compatibleWith(MGC_COMPATIBILITY)
    // A renamed, re-signed build can only launch once the signature check is bypassed.
    dependsOn(mgcBypassSignatureCheckPatch)

    val packageNameOption by stringOption(
        key = "packageName",
        default = "com.xiaomi.factory.mmi",
        title = "Package name",
        description = "The new package name for MGC.",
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
 * ("org.codeaurora.snapcam.fileprovider"); authorities lists are ';'-separated.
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
