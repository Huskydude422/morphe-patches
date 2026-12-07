/*
 * Brave Shields in menu.
 *
 * Hides the Shields (lion) button in the URL bar and turns the app-menu entry
 * "Make Brave default" into "Brave Shields", which opens the Shields panel.
 *
 * Nothing here pins obfuscated names or resource ids:
 *  - Toolbar: the onFinishInflate that reads "show_brave_rewards_icon"
 *    (BraveToolbarLayoutImpl). The extension finds the Shields views by their
 *    resource names, which Brave does not obfuscate.
 *  - Click: ChromeTabbedActivity's menu handler; the default-browser branch is
 *    the `if-ne` right before the "MobileMenuDefaultBrowserPromo" log. The menu
 *    item id is read from the `const` that branch compares against.
 *  - Menu entries: every builder that passes that item id to the menu-item
 *    factory (Context, ..., itemId, titleId, iconId, Z) -> PropertyModel gets its
 *    title swapped; a following Drawable load (the Brave logo) gets the Shields icon.
 *  - Visibility: the one-param (Context)Z "is Brave default?" check that skips the
 *    entry is forced false, so the entry also shows when Brave is already default.
 *
 * Verified on Brave Beta 1.102.61.
 */
package app.morphe.patches.brave

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.BytecodePatch
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.ResourcePatch
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import org.w3c.dom.Element

private const val SHIELDS_MENU_EXTENSION = "Lapp/morphe/extension/brave/ShieldsMenu;"
private const val SHIELDS_MENU_TITLE_STRING = "morphe_brave_shields_menu"
private const val TABBED_ACTIVITY = "Lorg/chromium/chrome/browser/ChromeTabbedActivity;"
private const val DEFAULT_BROWSER_PROMO_LOG = "MobileMenuDefaultBrowserPromo"
private const val PROPERTY_MODEL = "Lorg/chromium/ui/modelutil/PropertyModel;"
private const val DRAWABLE = "Landroid/graphics/drawable/Drawable;"

private fun shieldsInMenuCompatibilities() = listOf(
    Compatibility(
        name = "Brave Browser",
        packageName = "com.brave.browser",
        apkFileType = ApkFileType.APKM,
        appIconColor = 0xFF4500,
        targets = listOf(AppTarget(version = null, isExperimental = false)),
    ),
    braveBetaCompatibility(),
    Compatibility(
        name = "Brave Nightly",
        packageName = "com.brave.browser_nightly",
        apkFileType = ApkFileType.APKM,
        appIconColor = 0xFF4500,
        targets = listOf(AppTarget(version = null, isExperimental = true)),
    ),
)

/** BraveToolbarLayoutImpl.onFinishInflate: the only one reading the rewards-icon pref. */
internal object ShieldsToolbarInflateFingerprint : Fingerprint(
    name = "onFinishInflate",
    returnType = "V",
    parameters = emptyList(),
    strings = listOf("show_brave_rewards_icon"),
)

/** ChromeTabbedActivity's app-menu click handler (logs the default-browser promo). */
internal object DefaultBrowserMenuClickFingerprint : Fingerprint(
    definingClass = TABBED_ACTIVITY,
    returnType = "Z",
    strings = listOf(DEFAULT_BROWSER_PROMO_LOG),
)

private fun Instruction.literal(): Long? = (this as? WideLiteralInstruction)?.wideLiteral

private fun Instruction.methodRef(): MethodReference? =
    (this as? ReferenceInstruction)?.reference as? MethodReference

private fun Instruction.isInvoke(): Boolean = opcode.name.startsWith("INVOKE_")

/** The menu-item factory: (Context, menu delegate, itemId, titleId, iconId, Z) -> PropertyModel. */
private fun MethodReference.isMenuItemFactory(): Boolean {
    val params = parameterTypes.map { it.toString() }
    return returnType == PROPERTY_MODEL &&
        params.size == 6 &&
        params[0] == "Landroid/content/Context;" &&
        params.subList(2, 5) == listOf("I", "I", "I") &&
        params[5] == "Z"
}

/** Indexes of `const <id>` sites that feed the menu item id into the factory. */
private fun menuItemSites(instructions: List<Instruction>, itemId: Long): List<Int> =
    instructions.indices.filter { index ->
        instructions[index].literal() == itemId &&
            instructions.getOrNull(index + 1)?.literal() != null &&
            (index + 2..minOf(index + 5, instructions.lastIndex)).any {
                instructions[it].methodRef()?.isMenuItemFactory() == true
            }
    }

private val shieldsInMenuResourcePatch: ResourcePatch = resourcePatch(
    name = "Brave Shields in menu resources",
    description = "Adds the \"Brave Shields\" menu title.",
    default = false,
) {
    compatibleWith(*shieldsInMenuCompatibilities().toTypedArray())
    execute {
        val stringsPath = "res/values/strings.xml"
        if (!get(stringsPath).exists()) {
            get("res/values/morphe_brave_shields.xml").writeText(
                "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n" +
                    "    <string name=\"$SHIELDS_MENU_TITLE_STRING\">Brave Shields</string>\n</resources>\n",
            )
            return@execute
        }
        document(stringsPath).use { document ->
            val resources = document.documentElement
            val strings = document.getElementsByTagName("string")
            val existing = (0 until strings.length)
                .mapNotNull { strings.item(it) as? Element }
                .firstOrNull { it.getAttribute("name") == SHIELDS_MENU_TITLE_STRING }
            val target = existing ?: document.createElement("string").also {
                it.setAttribute("name", SHIELDS_MENU_TITLE_STRING)
                resources.appendChild(it)
            }
            target.textContent = "Brave Shields"
        }
    }
}

@Suppress("unused")
val braveShieldsInMenuPatch: BytecodePatch = bytecodePatch(
    name = "Shields in menu",
    description = "Hides the Brave Shields button in the address bar and replaces the " +
        "\"Make Brave default\" app-menu entry with a \"Brave Shields\" entry that opens Shields.",
    default = true,
) {
    compatibleWith(*shieldsInMenuCompatibilities().toTypedArray())
    dependsOn(shieldsInMenuResourcePatch)
    extendWith("extensions/extension.mpe")

    execute {
        // ── 1. Toolbar: hide the Shields button, remember it for the menu ──────────
        // Children exist when onFinishInflate starts, so hook its first instruction
        // (no return-site labels to worry about).
        ShieldsToolbarInflateFingerprint.method.addInstructions(
            0,
            "invoke-static {p0}, $SHIELDS_MENU_EXTENSION->onToolbarInflated(Landroid/view/View;)V",
        )

        // ── 2. Menu click: default-browser branch opens Shields instead ────────────
        val clickMethod = DefaultBrowserMenuClickFingerprint.method
        val clickInstructions = clickMethod.implementation!!.instructions.toList()
        val logIndex = clickInstructions.indexOfFirst {
            ((it as? ReferenceInstruction)?.reference as? StringReference)?.string ==
                DEFAULT_BROWSER_PROMO_LOG
        }
        val branchIndex = (logIndex downTo 0).firstOrNull {
            clickInstructions[it].opcode == Opcode.IF_NE
        } ?: error("Default-browser menu branch not found")
        val idConst = clickInstructions[branchIndex - 1]
        val menuItemId = idConst.literal()
            ?: error("Default-browser menu item id const not found")
        val scratchReg = (idConst as OneRegisterInstruction).registerA
        if ((clickInstructions[branchIndex] as TwoRegisterInstruction).registerB != scratchReg) {
            error("Default-browser menu branch does not compare against its item id")
        }
        clickMethod.addInstructions(
            branchIndex + 1,
            """
                invoke-static {}, $SHIELDS_MENU_EXTENSION->openShields()V
                const/16 v$scratchReg, 0x1
                return v$scratchReg
            """,
        )

        // ── 3. Menu entries: retitle + re-icon every builder of that item ──────────
        val builders = mutableListOf<MenuBuilder>()
        classDefForEach { classDef ->
            if (classDef.type == TABBED_ACTIVITY) return@classDefForEach
            classDef.methods.forEach { method ->
                val instructions = method.implementation?.instructions?.toList() ?: return@forEach
                if (menuItemSites(instructions, menuItemId).isEmpty()) return@forEach
                builders += MenuBuilder(
                    classDef.type,
                    method.name,
                    method.parameterTypes.map { it.toString() },
                    method.returnType,
                )
                val mutable = mutableClassDefBy(classDef).methods.first {
                    it.name == method.name &&
                        it.parameterTypes.map { p -> p.toString() } == method.parameterTypes.map { p -> p.toString() }
                }
                retitleMenuItem(mutable, menuItemId)
            }
        }
        if (builders.isEmpty()) error("No app-menu builder for the default-browser item found")

        // ── 4. Always show the entry (Brave hides it once it is the default browser) ─
        // Call sites of the no-arg builders: `invoke-static isDefault(Context)Z;
        // move-result vX; if-nez vX, :skip; ...; invoke builder()`.
        val noArgBuilders = builders.filter { it.params.isEmpty() && it.returnType != "V" }
        noArgBuilders.map { it.type }.distinct().forEach { ownerType ->
            classDefForEach { classDef ->
                if (classDef.type != ownerType) return@classDefForEach
                classDef.methods.forEach { method ->
                    val instructions = method.implementation?.instructions?.toList() ?: return@forEach
                    val gates = defaultBrowserGates(instructions, noArgBuilders)
                    if (gates.isEmpty()) return@forEach
                    val mutable = mutableClassDefBy(classDef).methods.first {
                        it.name == method.name &&
                            it.parameterTypes.map { p -> p.toString() } == method.parameterTypes.map { p -> p.toString() }
                    }
                    // Re-read from the mutable method: its list can index differently
                    // from the read-only view (switch payloads).
                    val mutableInstructions = mutable.implementation!!.instructions.toList()
                    defaultBrowserGates(mutableInstructions, noArgBuilders).sortedDescending().forEach { moveResultIndex ->
                        val reg = (mutableInstructions[moveResultIndex] as OneRegisterInstruction).registerA
                        mutable.addInstructions(moveResultIndex + 1, "const/16 v$reg, 0x0")
                    }
                }
            }
        }
    }
}

private data class MenuBuilder(
    val type: String,
    val name: String,
    val params: List<String>,
    val returnType: String,
)

/** move-result indexes of "is default browser" checks guarding a builder call. */
private fun defaultBrowserGates(
    instructions: List<Instruction>,
    builders: List<MenuBuilder>,
): List<Int> {
    val result = mutableListOf<Int>()
    instructions.forEachIndexed { callIndex, instruction ->
        val ref = instruction.methodRef() ?: return@forEachIndexed
        if (ref.parameterTypes.isNotEmpty()) return@forEachIndexed
        val isBuilderCall = builders.any {
            it.type == ref.definingClass && it.name == ref.name && it.returnType == ref.returnType
        }
        if (!isBuilderCall) return@forEachIndexed
        for (branchIndex in callIndex - 1 downTo maxOf(2, callIndex - 8)) {
            val branch = instructions[branchIndex]
            if (branch.opcode != Opcode.IF_NEZ) continue
            val reg = (branch as OneRegisterInstruction).registerA
            val moveResult = instructions[branchIndex - 1]
            val check = instructions[branchIndex - 2].methodRef()
            if (moveResult.opcode == Opcode.MOVE_RESULT &&
                (moveResult as OneRegisterInstruction).registerA == reg &&
                check != null &&
                check.returnType == "Z" &&
                check.parameterTypes.map { it.toString() } == listOf("Landroid/content/Context;")
            ) {
                result += branchIndex - 1
            }
            break
        }
    }
    return result
}

/** Swap the title (and the Brave-logo icon, if any) at every item site in [method]. */
private fun retitleMenuItem(method: MutableMethod, itemId: Long) {
    val instructions = method.implementation!!.instructions.toList()
    menuItemSites(instructions, itemId).sortedDescending().forEach { site ->
        val factoryIndex = (site + 2..minOf(site + 5, instructions.lastIndex)).first {
            instructions[it].methodRef()?.isMenuItemFactory() == true
        }
        // Icon: the first Drawable load right after the factory, e.g.
        // `invoke-static {ctx, app_icon}, ...(Context, I)Drawable; move-result-object vX`.
        val iconLoad = (factoryIndex + 1..minOf(factoryIndex + 6, instructions.lastIndex - 1)).firstOrNull {
            instructions[it].isInvoke() &&
                instructions[it].methodRef()?.returnType == DRAWABLE &&
                instructions[it + 1].opcode == Opcode.MOVE_RESULT_OBJECT
        }
        if (iconLoad != null) {
            val iconReg = (instructions[iconLoad + 1] as OneRegisterInstruction).registerA
            method.addInstructions(
                iconLoad + 2,
                """
                    invoke-static/range {v$iconReg .. v$iconReg}, $SHIELDS_MENU_EXTENSION->icon($DRAWABLE)$DRAWABLE
                    move-result-object v$iconReg
                """,
            )
        }
        val titleReg = (instructions[site + 1] as OneRegisterInstruction).registerA
        method.addInstructions(
            site + 2,
            """
                invoke-static/range {v$titleReg .. v$titleReg}, $SHIELDS_MENU_EXTENSION->titleId(I)I
                move-result v$titleReg
            """,
        )
    }
}
