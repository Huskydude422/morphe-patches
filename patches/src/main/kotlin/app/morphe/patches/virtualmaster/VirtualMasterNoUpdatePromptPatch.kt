/*
 * Virtual Master: no "update the app" prompt when downloading a ROM.
 *
 * Each ROM entry (RomModel) carries a `minimum_app_ver`. When you tap download, the ROM click
 * handler does:
 *
 *     if (!TextUtils.isEmpty(rom.getMinimum_app_ver())
 *             && AppUtils.getAppVersionName().compareTo(rom.getMinimum_app_ver()) < 0) {
 *         // show "please update the app" -> Google Play update flow
 *     }
 *
 * So a ROM that declares a newer minimum app version triggers the Play update flow — which a
 * re-signed, sideloaded build can't satisfy. Forcing RomModel.getMinimum_app_ver() to return an
 * empty string makes TextUtils.isEmpty() true at every call site, so the version check (and its
 * update prompt) is skipped and the download proceeds. The app's other ROM source (the Telegram
 * link) is untouched.
 *
 * getMinimum_app_ver() is a normal, clear-named getter (the rest of the app is obfuscated), which
 * makes it a stable anchor. The real field is left intact; only the getter is overridden, and it is
 * read nowhere that needs the true value.
 */
package app.morphe.patches.virtualmaster

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.BytecodePatch
import app.morphe.patcher.patch.bytecodePatch

private const val ROM_MODEL = "Lcom/android/vmapp/rom/RomModel;"

private val MinimumAppVerFingerprint = Fingerprint(
    definingClass = ROM_MODEL,
    name = "getMinimum_app_ver",
    returnType = "Ljava/lang/String;",
    parameters = emptyList(),
)

@Suppress("unused")
val virtualMasterNoUpdatePromptPatch: BytecodePatch = bytecodePatch(
    name = "No ROM update prompt",
    description = "Stops the \"update the app\" / Google Play update flow that appears when downloading " +
        "a ROM that asks for a newer app version.",
    default = true,
) {
    compatibleWith(VIRTUAL_MASTER_COMPATIBILITY)

    execute {
        MinimumAppVerFingerprint.method.addInstructions(
            0,
            """
                const-string v0, ""
                return-object v0
            """,
        )
    }
}
