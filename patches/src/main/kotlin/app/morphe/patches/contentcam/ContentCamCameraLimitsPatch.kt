package app.morphe.patches.contentcam

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.StringReference

/*
 * "60fps isn't available — Xiaomi doesn't offer 60fps to other apps" (and the matching 4K / 4K60
 * messages) are not a brand check. ContentCam probes what the camera HAL advertises to *this*
 * install and builds a CameraCapabilities object from it:
 *   supports4kLandscape   a 4:3 4K output size is listed
 *   supports60fps         a usable 4:3 size reaches 60fps
 *   aeReaches60           some CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES upper bound is >= 60
 *   hasAny60fpsSize       some output size has a min frame duration of <= 1/60 s
 *   supports4k60Source    the 4K source reaches 60fps
 * When a flag is false the app greys the option out and names the phone's brand as the reason.
 * HyperOS hides these modes from apps that aren't on its camera whitelist, so the probe fails
 * even when the hardware can do it.
 *
 * Forcing the flags alone only unlocks the toggles: when recording, the app pins the AE target
 * fps range by picking one of the *advertised* ranges (exact [fps, fps], else the narrowest
 * [x, fps]) and pins nothing when none match — so it would quietly keep recording at 30. The
 * range picker is therefore also changed to ask for [fps, fps] directly whenever more than 30fps
 * is wanted (60, and the 50fps PAL mode it probes for).
 *
 * Whether the sensor really delivers the frames is up to the HAL: it has to accept the request
 * for this package (the whitelisted package name from "Change package name" is what makes
 * HyperOS hand over the full camera). If it doesn't, it either clamps to 30 or the preview stalls
 * — turn this patch off again in that case. The encoder's own limits (HEVC availability, two 4K
 * streams at once) are real hardware limits and are left alone.
 */

/** True if any method of this class loads the given string constant. */
private fun ClassDef.loadsString(target: String): Boolean =
    methods.any { method ->
        method.implementation?.instructions?.any { instruction ->
            ((instruction as? ReferenceInstruction)?.reference as? StringReference)?.string == target
        } == true
    }

/** CameraCapabilities(source, 8 booleans, sensorOrientation, stabilization, manualSensor, iso, exposure, sizes). */
private val CameraCapabilitiesInitFingerprint = Fingerprint(
    name = "<init>",
    returnType = "V",
    custom = { method, classDef ->
        method.parameterTypes.size == 15 && classDef.loadsString("CameraCapabilities(source=")
    },
)

/** The AE target fps range picker: (advertised ranges, wanted fps) -> range or null. */
private val AeFpsRangePickerFingerprint = Fingerprint(
    returnType = "Landroid/util/Range;",
    parameters = listOf("[Landroid/util/Range;", "I"),
    // Static only. Not via accessFlags: those must match exactly (this one is public static final).
    custom = { method, _ -> AccessFlags.STATIC.isSet(method.accessFlags) },
)

@Suppress("unused")
val contentCamBypassCameraLimitsPatch = bytecodePatch(
    name = "Bypass camera limits",
    description = "Unlocks 60fps, 50fps, 4K and 4K60 when the phone hides them from third-party apps " +
        "(e.g. Xiaomi/HyperOS) and requests those frame rates directly. Use with a whitelisted package name; " +
        "if the camera then misbehaves, the phone really doesn't allow it.",
    default = false,
) {
    compatibleWith(CONTENTCAM_COMPATIBILITY)

    execute {
        // p2 supports4kLandscape, p3 supports60fps, p6 aeReaches60, p7 hasAny60fpsSize, p8 supports4k60Source.
        // Overwritten before the constructor stores them; HEVC (p9) and the 4:3-only flags stay as probed.
        CameraCapabilitiesInitFingerprint.method.addInstructions(
            0,
            """
            const/4 p2, 0x1
            const/4 p3, 0x1
            const/4 p6, 0x1
            const/4 p7, 0x1
            const/4 p8, 0x1
            """.trimIndent(),
        )

        // Above 30fps, ask for exactly [fps, fps] instead of only accepting an advertised range.
        AeFpsRangePickerFingerprint.method.addInstructions(
            0,
            """
            const/16 v0, 0x1e
            if-le p1, v0, :morphe_advertised_only
            invoke-static {p1}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;
            move-result-object v0
            new-instance v1, Landroid/util/Range;
            invoke-direct {v1, v0, v0}, Landroid/util/Range;-><init>(Ljava/lang/Comparable;Ljava/lang/Comparable;)V
            return-object v1
            :morphe_advertised_only
            nop
            """.trimIndent(),
        )
    }
}
