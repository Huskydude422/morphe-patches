package app.morphe.patches.pinterest.pin_menu.image_tools

import app.morphe.patches.pinterest.OverflowMenuBuilderFingerprint
import app.morphe.patches.shared.Constants.COMPATIBILITY_PINTEREST
import app.morphe.patches.shared.PatchLog
import app.morphe.patches.shared.addInstructionsAfterSuperConstructor
import app.morphe.patcher.patch.bytecodePatch

@Suppress("unused")
val pinMenuFilterPatch = bytecodePatch(
    name = "Filter pin menu actions",
    description = "Hides selected native pin menu actions by their localized labels, one per line.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_PINTEREST)
    extendWith("extensions/extension.mpe")
    execute {
        val method = OverflowMenuBuilderFingerprint.method
        method.addInstructionsAfterSuperConstructor(
            "invoke-static/range { p0 .. p0 }, " +
                "Lapp/morphe/extension/pinterest/PinterestUtils;->filterPinMenu(Ljava/lang/Object;)V",
        )
        PatchLog.hooked("Filter pin menu actions", method, "deferred native action filter")
    }
}
