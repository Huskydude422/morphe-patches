package app.morphe.patches.googlephotos

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch

// Based on RookieEnough/De-Vanced Google Photos DCIM backup control patch.
@Suppress("unused")
val googlePhotosDcimBackupControlPatch = bytecodePatch(
    name = "Enable DCIM folders backup control",
    description = "Allows controlling Camera and other DCIM folder backup individually.",
    default = true,
) {
    compatibleWith(GOOGLE_PHOTOS_COMPATIBILITY)

    execute {
        // return false
        IsDcimFolderBackupControlDisabledFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return v0
            """.trimIndent(),
        )
    }
}
