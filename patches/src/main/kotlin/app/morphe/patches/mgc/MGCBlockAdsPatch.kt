/*
 * MGC: block the BSG WebView ads.
 *
 * This "snap" build is a BSG (dev-bsg) Google Camera port that injects a WebView ad engine into the
 * camera viewfinder. The engine is the only class used as the sole constructor argument of the app's
 * one WebViewClient subclass, and it is displayed by its single no-argument void method, which the
 * viewfinder constructor calls. Forcing that method to return at once removes the ad view regardless
 * of the "Close forever(ads)" flag's state, so even a device that already enabled ads gets none.
 *
 * The anchor is structural (the WebViewClient relationship), so the patch does not depend on the
 * author's obfuscated class or method names, and it edits only a normal Java method — never the
 * Pairip VM stubs — so the camera pipeline is untouched. Verified on MGC 9.6.080 V54.
 *
 * NOTE: this intentionally does NOT touch the first-run promo popup ("Turned on by default" /
 * Telegram advert). That popup is shown by a method (Lmql.b in this build) that also runs the
 * camera's own first-run and rotation setup, so blanking the whole method crashed startup. With ads
 * already dead here, the popup is a one-time annoyance (just press "Done"); a surgical skip of only
 * its promo branch is a follow-up once the base build is confirmed stable.
 */
package app.morphe.patches.mgc

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.BytecodePatch
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val WEB_VIEW_CLIENT = "Landroid/webkit/WebViewClient;"

@Suppress("unused")
val mgcBlockAdsPatch: BytecodePatch = bytecodePatch(
    name = "Block BSG ads",
    description = "Removes the WebView ads injected into the camera viewfinder by the BSG port.",
    default = true,
) {
    compatibleWith(MGC_COMPATIBILITY)

    execute {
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

        // Its display method is the no-arg void method invoked from another class's constructor
        // (the viewfinder). Neutralize it so no ad view is ever built.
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
