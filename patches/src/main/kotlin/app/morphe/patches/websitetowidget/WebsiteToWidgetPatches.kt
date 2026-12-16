package app.morphe.patches.websitetowidget

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructionsOrNull
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

/*
 * Website to Widget · Web Alerts (com.websitetowidget.app) 1.1.5.
 *
 * Premium ("Pro") is the one-time "pro_lifetime" in-app product. The whole app gates on a single
 * check — ProBilling.isProOwned() — that returns `status == PRO`, where the status enum is
 * FREE / PENDING / PRO. That one method is called from ~20 places (view models, the widget edit
 * screen, the update worker, click handlers), so forcing it to report "owned" unlocks everything.
 *
 * The app ships no ad SDK (no AdMob, no ad permissions), so there are no ads to remove.
 *
 * The "nags" are the dashboard restriction-warning card: it pushes you to disable battery
 * optimization and turn on background autostart (and, on MIUI/Xiaomi, the autostart prompt). A
 * single helper decides which warning to show, returning an enum
 * NONE / SYSTEM_ONLY / MIUI_AUTOSTART_ONLY / BOTH / HEALTH_DEGRADED. Forcing it to NONE makes the
 * card never appear. The onboarding wizard is left untouched.
 */

internal val WEBSITE_TO_WIDGET_COMPATIBILITY = Compatibility(
    name = "Website to Widget",
    packageName = "com.websitetowidget.app",
    apkFileType = ApkFileType.XAPK,
    appIconColor = 0x1E2A4A,
    targets = listOf(AppTarget(version = "1.1.5", versionCode = 16)),
)

private const val PAIRIP_LICENSE_CLIENT = "Lcom/pairip/licensecheck/LicenseClient;"

/**
 * PairIP's license entry point, called from its Application.attachBaseContext and its
 * LicenseContentProvider.onCreate. On a re-signed install it asks Play whether the install is
 * licensed and, when it isn't, shows "Get this app from Play" and closes the app. Making it return
 * at once means no check (or paywall hand-off) ever starts. The class name is kept by PairIP, so it
 * is a stable anchor; the app's own code never calls it, so nothing depends on its result.
 */
private val PairipCheckLicenseFingerprint = Fingerprint(
    definingClass = PAIRIP_LICENSE_CLIENT,
    name = "checkLicense",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
)

@Suppress("unused")
val websiteToWidgetDisableLicenseCheckPatch = bytecodePatch(
    name = "Disable license check",
    description = "Stops the Google Play license check that closes the app when it isn't installed from Play.",
    default = true,
) {
    compatibleWith(WEBSITE_TO_WIDGET_COMPATIBILITY)

    execute {
        PairipCheckLicenseFingerprint.method.addInstructions(0, "return-void")
    }
}

/** True if any method of this class loads the given string constant. */
private fun ClassDef.loadsString(target: String): Boolean =
    methods.any { method ->
        method.implementation?.instructions?.any { instruction ->
            ((instruction as? ReferenceInstruction)?.reference as? StringReference)?.string == target
        } == true
    }

/**
 * `ProBilling.isProOwned()` — the no-argument boolean that the whole app checks for Pro.
 *
 * Anchored on the billing class rather than its obfuscated name: the defining class is the only
 * one that loads both the SKU ("pro_lifetime") and its ownership-cache key ("owns_pro"), and
 * `isProOwned` is its only no-argument boolean method.
 */
private val IsProOwnedFingerprint = Fingerprint(
    returnType = "Z",
    parameters = listOf(),
    custom = { _, classDef ->
        classDef.loadsString("pro_lifetime") && classDef.loadsString("owns_pro")
    },
)

@Suppress("unused")
val websiteToWidgetUnlockProPatch = bytecodePatch(
    name = "Unlock Pro",
    description = "Unlocks every Pro feature without a purchase.",
    default = true,
) {
    compatibleWith(WEBSITE_TO_WIDGET_COMPATIBILITY)

    execute {
        // v0 is a free local in isProOwned() (the frame holds only the receiver otherwise).
        IsProOwnedFingerprint.method.addInstructions(0, "const/4 v0, 0x1\nreturn v0")
    }
}

/**
 * The dashboard restriction-warning selector: `(healthState, Z, Z, Z, extra) -> Warning`.
 *
 * Identified structurally so no obfuscated name is pinned: it takes five parameters whose middle
 * three are booleans, returns an enum, and its body returns three or more constants of that same
 * enum. The first enum constant it loads is the all-clear value (NONE), returned by the method's
 * early short-circuit — that is the constant forced here.
 */
private val RestrictionWarningFingerprint = Fingerprint(
    custom = { method, _ ->
        val returnType = method.returnType
        val params = method.parameterTypes.map { it.toString() }
        returnType.startsWith("L") && returnType.endsWith(";") &&
            params.size == 5 &&
            params[0].startsWith("L") && params[4].startsWith("L") &&
            params[1] == "Z" && params[2] == "Z" && params[3] == "Z" &&
            (method.implementation?.instructions?.count { instruction ->
                val field = (instruction as? ReferenceInstruction)?.reference as? FieldReference
                field != null && field.definingClass == returnType && field.type == returnType
            } ?: 0) >= 3
    },
)

@Suppress("unused")
val websiteToWidgetRemoveNagsPatch = bytecodePatch(
    name = "Remove setup nags",
    description = "Hides the dashboard warning that nags you to change battery and autostart settings.",
    default = true,
) {
    compatibleWith(WEBSITE_TO_WIDGET_COMPATIBILITY)

    execute {
        val method = RestrictionWarningFingerprint.method
        val returnType = method.returnType

        // The all-clear result (NONE) is the first constant of the method's own enum that it loads.
        val none = method.instructionsOrNull.orEmpty().firstNotNullOfOrNull { instruction ->
            if (instruction.opcode != Opcode.SGET_OBJECT) {
                null
            } else {
                ((instruction as ReferenceInstruction).reference as? FieldReference)
                    ?.takeIf { it.definingClass == returnType && it.type == returnType }
            }
        } ?: throw PatchException("Could not find the NONE warning constant")

        method.addInstructions(
            0,
            "sget-object v0, ${none.definingClass}->${none.name}:${none.type}\n" +
                "return-object v0",
        )
    }
}
