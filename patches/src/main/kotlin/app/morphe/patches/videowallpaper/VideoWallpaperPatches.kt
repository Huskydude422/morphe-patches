package app.morphe.patches.videowallpaper

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructionsOrNull
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

/*
 * Video (.GIF;.MP4) to Wallpaper (com.koncius.video.wallpaper) 1.1.15.
 *
 * The only paid feature is the one-time "com.koncius.video.wallpaper.purchase" product: without it
 * the "add wallpaper" button only works while the list is empty (one wallpaper), otherwise it opens
 * the purchase dialog. The button's click handler decides with
 *     purchasedProducts.contains("com.koncius.video.wallpaper.purchase")
 * The list is filled from Play Billing, so the contains() result is forced to true instead.
 *
 * The app ships no ad SDK (only Firebase Analytics), so there are no ads to remove.
 *
 * The rating prompt is a bundled "RatingDialog" (shown from MainActivity.onCreate once the session
 * counter reaches its threshold). Its show() returns at once, so the dialog never appears; the session
 * counter is not touched either.
 */

private const val PREMIUM_PRODUCT = "com.koncius.video.wallpaper.purchase"

internal val VIDEO_WALLPAPER_COMPATIBILITY = Compatibility(
    name = "Video to Wallpaper",
    packageName = "com.koncius.video.wallpaper",
    apkFileType = ApkFileType.APKM,
    appIconColor = 0xFF9090,
    targets = listOf(AppTarget(version = "1.1.15", versionCode = 21)),
)

/** MainActivity's click listener (one class for all its buttons, switched on an id). */
private val AddWallpaperClickFingerprint = Fingerprint(
    name = "onClick",
    returnType = "V",
    parameters = listOf("Landroid/view/View;"),
    strings = listOf(PREMIUM_PRODUCT),
    custom = { method, _ ->
        method.instructionsOrNull?.any { instruction ->
            val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
            reference?.definingClass == "Ljava/util/ArrayList;" && reference.name == "contains"
        } == true
    },
)

@Suppress("unused")
val videoWallpaperUnlockPremiumPatch = bytecodePatch(
    name = "Unlock premium",
    description = "Unlocks the premium purchase: add as many video wallpapers as you like.",
    default = true,
) {
    compatibleWith(VIDEO_WALLPAPER_COMPATIBILITY)

    execute {
        AddWallpaperClickFingerprint.method.apply {
            val instructions = instructionsOrNull!!.toList()
            var patched = 0
            instructions.forEachIndexed { index, instruction ->
                // const-string vX, "…purchase"  ->  invoke-virtual {list, vX}, ArrayList.contains  ->  move-result vY
                if (instruction.opcode != Opcode.CONST_STRING) return@forEachIndexed
                val string = ((instruction as ReferenceInstruction).reference as StringReference).string
                if (string != PREMIUM_PRODUCT) return@forEachIndexed
                val invoke = instructions.getOrNull(index + 1) ?: return@forEachIndexed
                val reference = (invoke as? ReferenceInstruction)?.reference as? MethodReference
                if (reference?.definingClass != "Ljava/util/ArrayList;" || reference.name != "contains") {
                    return@forEachIndexed
                }
                val moveResult = instructions.getOrNull(index + 2) ?: return@forEachIndexed
                if (moveResult.opcode != Opcode.MOVE_RESULT) return@forEachIndexed
                val register = (moveResult as OneRegisterInstruction).registerA
                replaceInstruction(index + 2, "const/16 v$register, 0x1")
                patched++
            }
            if (patched == 0) throw PatchException("Premium check not found")
        }
    }
}

/** RatingDialog.show(): the only method reading both of its preference keys. */
private val RatingDialogShowFingerprint = Fingerprint(
    name = "show",
    returnType = "V",
    parameters = listOf(),
    strings = listOf("show_never", "session_count"),
)

@Suppress("unused")
val videoWallpaperRemoveRatePromptPatch = bytecodePatch(
    name = "Remove rate prompt",
    description = "The app never asks you to rate it.",
    default = true,
) {
    compatibleWith(VIDEO_WALLPAPER_COMPATIBILITY)

    execute {
        RatingDialogShowFingerprint.method.addInstructions(0, "return-void")
    }
}
