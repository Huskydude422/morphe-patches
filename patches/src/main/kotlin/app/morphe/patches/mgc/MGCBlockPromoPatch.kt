/*
 * MGC: block the BSG promo + ads.
 *
 * This "snap" build is a BSG (dev-bsg) Google Camera port. On top of GCam it injects two things the
 * author monetises with:
 *
 *  1. A first-run popup titled "Turned on by default" advertising the BSG Telegram group and mod
 *     site, with a "Close forever(ads)" button that — as the label admits — switches on ads if you
 *     dismiss it permanently. It is shown by one method that reads the author's own first-run flags,
 *     stored base64-obfuscated: "perf_has_run_education" (was the promo shown) and
 *     "perf_has_run_close" (did the user pick "Close forever"). Forcing that method to return at once
 *     means the popup never appears and the ads-enable bookkeeping never runs.
 *
 *  2. The ads themselves: a WebView engine injected into the camera viewfinder. The engine is the
 *     only class used as the sole constructor argument of the app's one WebViewClient subclass, and
 *     it is shown by its single no-argument void method, which the viewfinder constructor calls.
 *     Forcing that method to return at once removes the ad view regardless of the flag's state, so
 *     even a device that already pressed "Close forever" gets no ads.
 *
 * Both anchors are structural (the base64 flag keys; the WebViewClient relationship), so the patch
 * does not depend on the author's obfuscated class or method names. It only edits normal Java
 * methods — never the Pairip VM stubs — so the camera pipeline is untouched. Verified on MGC
 * 9.6.080 V54.
 */
package app.morphe.patches.mgc

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.BytecodePatch
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

// base64("perf_has_run_education") and base64("perf_has_run_close"): the BSG first-run flag keys.
private const val FLAG_EDUCATION = "cGVyZl9oYXNfcnVuX2VkdWNhdGlvbg=="
private const val FLAG_CLOSE = "cGVyZl9oYXNfcnVuX2Nsb3Nl"
private const val WEB_VIEW_CLIENT = "Landroid/webkit/WebViewClient;"

/** The first-run promo handler: the one method that references both BSG first-run flag keys. */
private val FirstRunPromoFingerprint = Fingerprint(
    returnType = "V",
    strings = listOf(FLAG_EDUCATION, FLAG_CLOSE),
)

@Suppress("unused")
val mgcBlockPromoPatch: BytecodePatch = bytecodePatch(
    name = "Block BSG promo and ads",
    description = "Removes the BSG first-run popup (\"Turned on by default\" / Telegram advert) and " +
        "the WebView ads it enables.",
    default = true,
) {
    compatibleWith(MGC_COMPATIBILITY)

    execute {
        // ── 1. First-run promo popup: return immediately ──────────────────────────
        FirstRunPromoFingerprint.method.addInstructions(0, "return-void")

        // ── 2. Ad engine: the WebViewClient subclass's owner, shown from the viewfinder ──
        // The ad engine is the sole constructor-arg type of the app's WebViewClient subclass.
        val adEngineClasses = buildSet {
            classDefForEach { classDef ->
                if (classDef.superclass != WEB_VIEW_CLIENT) return@classDefForEach
                val constructor = classDef.methods.firstOrNull { it.name == "<init>" } ?: return@classDefForEach
                val params = constructor.parameterTypes.map { it.toString() }
                if (params.size == 1 && params[0].startsWith("L")) add(params[0])
            }
        }
        if (adEngineClasses.isEmpty()) error("BSG ad engine (WebViewClient owner) not found")

        // Its display method is the no-arg void method invoked from another class's constructor.
        val displayMethods = mutableMapOf<String, MutableSet<String>>()
        classDefForEach { classDef ->
            if (classDef.type in adEngineClasses) return@classDefForEach
            classDef.methods.forEach { method ->
                if (method.name != "<init>") return@forEach
                method.implementation?.instructions?.forEach { instruction ->
                    val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
                        ?: return@forEach
                    if (reference.definingClass in adEngineClasses &&
                        reference.parameterTypes.isEmpty() &&
                        reference.returnType == "V"
                    ) {
                        displayMethods.getOrPut(reference.definingClass) { mutableSetOf() } += reference.name
                    }
                }
            }
        }

        var neutralized = 0
        classDefForEach { classDef ->
            val names = displayMethods[classDef.type] ?: return@classDefForEach
            classDef.methods.forEach { method ->
                if (method.name in names && method.parameterTypes.isEmpty() && method.returnType == "V") {
                    mutableClassDefBy(classDef).methods
                        .first { it.name == method.name && it.parameterTypes.isEmpty() && it.returnType == "V" }
                        .addInstructions(0, "return-void")
                    neutralized++
                }
            }
        }
        if (neutralized == 0) error("BSG ad display method not found")
    }
}
