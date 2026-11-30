/*
 * Brave Chrome-like look.
 *
 * Brave is Chromium with its own palette and a few layout defaults on top. This
 * patch takes those back towards stock Chromium / Chrome:
 *
 *  - Colors: every color literal in the values colors.xml / styles.xml files and
 *    the res/color selectors that Chromium itself does not use is moved onto
 *    Chromium's palette - grays with a hue become neutral grays of the same
 *    lightness, Brave's blurple / indigo family becomes Google blue of the same
 *    lightness. Lightness is kept, so contrast and the light/dark split stay as
 *    Brave designed them. Brave's orange brand colors and status colors are left
 *    alone. Colors Chromium ships too (CHROMIUM_COLORS, taken from a Chromium
 *    build) are never touched, so Chromium's own UI keeps its exact values.
 *    Optionally the same is done to vector icons.
 *  - Material You: Chrome follows the wallpaper colors on Android 12+, so the
 *    "Dynamic colors" switch defaults to on (it can still be turned off).
 *  - Toolbar: Chrome keeps the toolbar at the top, so the bottom toolbar defaults
 *    to off (Appearance > Bottom toolbar still turns it back on).
 *  - The Brave Rewards button in the address bar defaults to hidden.
 *
 * Resource and file names in release builds are obfuscated, so the color pass
 * works on values and the bytecode pass on preference-key strings.
 */
package app.morphe.patches.brave

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.BytecodePatch
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.ResourcePatch
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ThreeRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import java.io.File
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

// ---------------------------------------------------------------- colors

/** Every ARGB color literal of a Chromium 14x build (Cromite arm64 ChromePublic). Left untouched. */
private val CHROMIUM_COLORS: Set<Int> = listOf(
    "00000000,0a000000,0d000000,0dffffff,0f000000,0fffffff,1425272b,14e3e3e3",
    "14ffffff,19000000,191f1f1f,19a8c7fa,19e3e3e3,19ffffff,1affffff,1d000000",
    "1ee3e3e3,1f000000,1f0b57d0,1fffffff,24000000,26c4c7c5,29ffffff,2effffff",
    "33000000,33444746,33a8c7fa,33e1e3e1,33eceef4,33ffffff,36ffffff,39000000",
    "3d0b57d0,3dffffff,4d000000,4d0b57d0,4dffffff,51ffffff,52000000,61000000",
    "61062e6f,611f1f1f,61303030,61e1e2e8,61e3e3e3,61ffffff,66000000,66009688",
    "6680cbc4,6a0b57d0,6b000000,80000000,800b57d0,803c4043,80ffffff,8a000000",
    "991f1f1f,99ffed45,99ffffff,a6000000,a6ffffff,b3ffffff,bfffffff,de000000",
    "e6616161,e6ffffff,eb101418,ff000000,ff00164d,ff001944,ff001f26,ff002022",
    "ff002108,ff002110,ff00297b,ff003293,ff00363a,ff003641,ff00381f,ff003914",
    "ff003f66,ff004347,ff004619,ff004a77,ff005789,ff007b83,ff008577,ff00af57",
    "ff012c6f,ff018786,ff036b63,ff03dac6,ff041e49,ff047db7,ff057c84,ff062e6f",
    "ff072711,ff0842a0,ff0b57d0,ff0e0e0e,ff0f0d13,ff0f5223,ff121212,ff131314",
    "ff141218,ff141414,ff146c2e,ff161e21,ff171c22,ff181e00,ff188038,ff1a73e8",
    "ff1a7736,ff1b1b1b,ff1b1b1c,ff1b6ef3,ff1d192b,ff1d1b20,ff1e1f20,ff1e6586",
    "ff1f1f1f,ff202124,ff21005d,ff211f26,ff212121,ff25272b,ff263238,ff270057",
    "ff271900,ff280255,ff28282a,ff28282b,ff282a2c,ff2b2930,ff2c3137,ff2d2e31",
    "ff2f1400,ff303030,ff31111d,ff313336,ff3186ff,ff321200,ff322f35,ff323232",
    "ff325ccd,ff332d41,ff333537,ff346bf1,ff354000,ff36343b,ff3700b3,ff37393b",
    "ff37393d,ff373c42,ff381e72,ff3998d3,ff3a0907,ff3b0030,ff3b3400,ff3b383e",
    "ff3b5f99,ff3c4043,ff3c6a31,ff3d0023,ff400b84,ff410002,ff410e0b,ff412d00",
    "ff42008a,ff424242,ff4285f4,ff444746,ff474747,ff492532,ff49454f,ff4a4458",
    "ff4c8df6,ff4d2600,ff4e9fff,ff4f3700,ff4f378b,ff4fa0ff,ff5000a5,ff522302",
    "ff566253,ff5a595b,ff5a5f66,ff5ab3f0,ff5e5e5e,ff5f005e,ff5f6368,ff5fb0a7",
    "ff601410,ff60150f,ff607d8b,ff616161,ff6200ee,ff620438,ff625b71,ff633b48",
    "ff637505,ff6750a4,ff690005,ff6991d6,ff6b5395,ff6dd58c,ff705e01,ff71787e",
    "ff72005f,ff747775,ff757575,ff78d9ec,ff79747e,ff7ad4dd,ff7c31e6,ff7cacf8",
    "ff7d5260,ff7e0008,ff7eb06e,ff7fa87f,ff7fcfff,ff80868b,ff80cbc4,ff81a3e2",
    "ff81c995,ff81da8d,ff844b7e,ff88e3eb,ff8ab4f8,ff8c1d18,ff8e918f,ff8f4f1c",
    "ff8f8f8f,ff8fe89a,ff909090,ff924759,ff938f99,ff97f1fa,ff999999,ff9aa695",
    "ff9cf7a7,ffa142f4,ffa8c7fa,ffababab,ffacedff,ffb00020,ffb196de,ffb3261e",
    "ffb5c4ff,ffba86fc,ffbba247,ffbbd05f,ffbdbdbd,ffbdc1c6,ffbeefbb,ffc2e7ff",
    "ffc37e3b,ffc3c7cf,ffc4c7c5,ffc4eed0,ffc58af9,ffc7c7c7,ffc9af35,ffc9df6b",
    "ffcac4d0,ffcc06ab,ffcc4e00,ffccc2dc,ffcf6679,ffcf8dc5,ffd01884,ffd0bcff",
    "ffd0e4ff,ffd1e1ff,ffd32f2f,ffd3dbe5,ffd3e3fd,ffd5bbff,ffd6d7d7,ffd7ed78",
    "ffd8f6ff,ffd93025,ffdadce0,ffdbe1ff,ffdde3ea,ffddf8d8,ffded8e1,ffdee3eb",
    "ffdf000c,ffdf9058,ffdff3ff,ffe1e2e8,ffe1e3e1,ffe2899c,ffe3e3e3,ffe3f2fd",
    "ffe5fb84,ffe6e0e9,ffe7e0ec,ffe7f2ff,ffe8710a,ffe8def8,ffe9eef6,ffea4335",
    "ffeaddff,ffecdcff,ffece6f0,ffecf3fe,ffedf1f9,ffedf2fa,ffeedcfe,ffeef1f6",
    "ffefb8c8,ffeff0ff,fff0f4f9,fff1f1f1,fff28b82,fff2b8b5,fff2f2f2,fff2f5fb",
    "fff3edf7,fff5eff7,fff5f5f5,fff7ecfe,fff7edff,fff7f2fa,fff7f9fc,fff8f1e3",
    "fff8f9fa,fff8fafd,fff9ab00,fff9bc41,fff9dedc,fffafafa,fffbbc04,fffc413d",
    "fffcad70,fffcbd00,fffdd663,fffdfcfb,fffef7ff,ffff5722,ffff7043,ffff8bcb",
    "ffff9632,ffffade2,ffffb4ab,ffffbe00,ffffcd71,ffffd8e4,ffffd8ee,ffffd8ef",
    "ffffdad6,ffffdadc,ffffdcc3,ffffde43,ffffe07c,ffffecee,ffffecf4,ffffecf6",
    "ffffede1,ffffedea,ffffeed8,fffff2b4,ffffff00,ffffffff",
).joinToString(",").split(',').map { it.toLong(16).toInt() }.toSet()

/** Google's baseline primary tonal palette (tones 10..95), the blue Chrome uses without Material You. */
private val GOOGLE_PRIMARY = listOf(
    0x041e49, 0x062e6f, 0x0842a0, 0x0b57d0, 0x1b6ef3, 0x4c8df6, 0x7cacf8, 0xa8c7fa, 0xd3e3fd, 0xecf3fe,
)

/** Below this CIELAB chroma a color counts as a gray (Brave's grays are tinted blue-violet). */
private const val NEUTRAL_MAX_CHROMA = 18.0

/** CIELAB hue range of Brave's blurple / indigo / violet accents. Orange, red, green, pink stay. */
private const val ACCENT_HUE_MIN = 245.0
private const val ACCENT_HUE_MAX = 320.0

private data class Lch(val l: Double, val c: Double, val h: Double)

private fun srgbToLinear(v: Int): Double {
    val c = v / 255.0
    return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
}

private fun linearToSrgb(v: Double): Int {
    val c = v.coerceIn(0.0, 1.0)
    val s = if (c <= 0.0031308) 12.92 * c else 1.055 * c.pow(1 / 2.4) - 0.055
    return (s * 255).roundToInt().coerceIn(0, 255)
}

private fun rgbToLab(rgb: Int): DoubleArray {
    val r = srgbToLinear((rgb shr 16) and 0xFF)
    val g = srgbToLinear((rgb shr 8) and 0xFF)
    val b = srgbToLinear(rgb and 0xFF)
    val x = (0.4124 * r + 0.3576 * g + 0.1805 * b) / 0.95047
    val y = 0.2126 * r + 0.7152 * g + 0.0722 * b
    val z = (0.0193 * r + 0.1192 * g + 0.9505 * b) / 1.08883
    fun f(t: Double) = if (t > 0.008856) t.pow(1.0 / 3) else 7.787 * t + 16.0 / 116
    val fx = f(x); val fy = f(y); val fz = f(z)
    return doubleArrayOf(116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz))
}

private fun labToRgb(l: Double, a: Double, b: Double): Int {
    val fy = (l + 16) / 116
    val fx = fy + a / 500
    val fz = fy - b / 200
    fun fi(t: Double) = if (t * t * t > 0.008856) t * t * t else (t - 16.0 / 116) / 7.787
    val x = fi(fx) * 0.95047
    val y = fi(fy)
    val z = fi(fz) * 1.08883
    val r = 3.2406 * x - 1.5372 * y - 0.4986 * z
    val g = -0.9689 * x + 1.8758 * y + 0.0415 * z
    val bl = 0.0557 * x - 0.2040 * y + 1.0570 * z
    return (linearToSrgb(r) shl 16) or (linearToSrgb(g) shl 8) or linearToSrgb(bl)
}

private fun lch(rgb: Int): Lch {
    val (l, a, b) = rgbToLab(rgb).let { Triple(it[0], it[1], it[2]) }
    return Lch(l, hypot(a, b), (Math.toDegrees(atan2(b, a)) + 360) % 360)
}

private val GOOGLE_PRIMARY_LCH = GOOGLE_PRIMARY.map(::lch).sortedBy { it.l }

/** Chroma and hue of Google blue at lightness [l], interpolated along the tonal palette. */
private fun googleBlueAt(l: Double): Pair<Double, Double> {
    val p = GOOGLE_PRIMARY_LCH
    if (l <= p.first().l) return p.first().c to p.first().h
    if (l >= p.last().l) return p.last().c to p.last().h
    val i = p.indexOfLast { it.l <= l }
    val a = p[i]; val b = p[i + 1]
    val t = (l - a.l) / (b.l - a.l)
    return (a.c + (b.c - a.c) * t) to (a.h + (b.h - a.h) * t)
}

/** [argb] on Chromium's palette, or [argb] itself when it is Chromium's or not one of Brave's grays / accents. */
internal fun chromiumColor(argb: Int): Int {
    if (argb in CHROMIUM_COLORS) return argb
    val alpha = argb and 0xFF000000.toInt()
    val rgb = argb and 0xFFFFFF
    val (l, c, h) = lch(rgb)
    val out = when {
        c < NEUTRAL_MAX_CHROMA -> labToRgb(l, 0.0, 0.0)
        h in ACCENT_HUE_MIN..ACCENT_HUE_MAX -> {
            val (gc, gh) = googleBlueAt(l)
            val chroma = minOf(c, gc * 1.1)
            val rad = Math.toRadians(gh)
            labToRgb(l, chroma * cos(rad), chroma * sin(rad))
        }
        else -> return argb
    }
    return alpha or out
}

private val HEX = Regex("""#([0-9A-Fa-f]{3,8})\b""")

/** Replaces one `#rgb / #argb / #rrggbb / #aarrggbb` literal, keeping its written length (short forms expand). */
private fun recolorHex(match: MatchResult): String {
    val digits = match.groupValues[1]
    val argb = when (digits.length) {
        3 -> (0xFF shl 24) or digits.map { "$it$it".toInt(16) }.let { (r, g, b) -> (r shl 16) or (g shl 8) or b }
        4 -> digits.map { "$it$it".toInt(16) }.let { (a, r, g, b) -> (a shl 24) or (r shl 16) or (g shl 8) or b }
        6 -> (0xFF shl 24) or digits.toInt(16)
        8 -> digits.toLong(16).toInt()
        else -> return match.value
    }
    val out = chromiumColor(argb)
    if (out == argb) return match.value
    val hasAlpha = digits.length == 4 || digits.length == 8
    return if (hasAlpha) "#%08x".format(out) else "#%06x".format(out and 0xFFFFFF)
}

private val VALUE_COLOR = Regex("""(>\s*)(#[0-9A-Fa-f]{3,8})(\s*<)""")
private val ATTR_COLOR = Regex("""(:(?:color|fillColor|strokeColor|startColor|centerColor|endColor|tint)="\s*)(#[0-9A-Fa-f]{3,8})(")""")

private fun rewrite(file: File, pattern: Regex): Int {
    val text = file.readText()
    var n = 0
    val out = pattern.replace(text) { m ->
        val replaced = HEX.replace(m.groupValues[2], ::recolorHex)
        if (replaced != m.groupValues[2]) n++
        m.groupValues[1] + replaced + m.groupValues[3]
    }
    if (n > 0) file.writeText(out)
    return n
}

private fun chromeLookCompatibilities() = listOf(
    Compatibility(
        name = "Brave Browser",
        packageName = "com.brave.browser",
        apkFileType = ApkFileType.APKM,
        appIconColor = 0xFF4500,
        targets = listOf(AppTarget(version = null, isExperimental = true)),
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

private val braveChromeLookResourcePatch: ResourcePatch = resourcePatch(
    name = "Brave Chrome-like look resources",
    description = "Moves Brave's palette onto Chromium's.",
    default = false,
) {
    compatibleWith(*chromeLookCompatibilities().toTypedArray())
    execute {
        val options = braveChromeLookPatch.options
        if (options["recolor"].value == false) return@execute
        val icons = options["recolorIcons"].value == true
        val res = get("res")
        var values = 0
        var selectors = 0
        var drawables = 0
        res.listFiles()?.filter { it.isDirectory }?.forEach { dir ->
            val files = dir.listFiles { f -> f.isFile && f.extension == "xml" } ?: return@forEach
            when {
                dir.name.startsWith("values") -> files
                    .filter { it.name == "colors.xml" || it.name == "styles.xml" }
                    .forEach { values += rewrite(it, VALUE_COLOR) }
                dir.name.startsWith("color") -> files.forEach { selectors += rewrite(it, ATTR_COLOR) }
                icons && dir.name.startsWith("drawable") -> files.forEach { drawables += rewrite(it, ATTR_COLOR) }
            }
        }
        println("[Chrome look] Recolored $values value colors, $selectors selector colors, $drawables icon colors")
    }
}

// ---------------------------------------------------------------- defaults

private const val SHARED_PREFERENCES_MANAGER = "Lorg/chromium/base/shared_preferences/SharedPreferencesManager;"
private const val DYNAMIC_COLORS_KEY = "brave_android_dynamic_colors_enabled"
private const val BOTTOM_TOOLBAR_KEY = "brave_bottom_toolbar_enabled_key"
private const val BOTTOM_TOOLBAR_FIRST_RUN_KEY = "brave_bottom_toolbar_enabled"
private const val REWARDS_ICON_KEY = "show_brave_rewards_icon"

private fun registersOf(i: Instruction): List<Int> = when (i) {
    is FiveRegisterInstruction -> listOf(i.registerC, i.registerD, i.registerE, i.registerF, i.registerG).take(i.registerCount)
    is RegisterRangeInstruction -> (i.startRegister until i.startRegister + i.registerCount).toList()
    is ThreeRegisterInstruction -> listOf(i.registerA, i.registerB, i.registerC)
    is TwoRegisterInstruction -> listOf(i.registerA, i.registerB)
    is OneRegisterInstruction -> listOf(i.registerA)
    else -> emptyList()
}

/** True when [register] is written before it is read again after [from] (or never used again). */
private fun clobberable(instructions: List<Instruction>, from: Int, register: Int): Boolean {
    for (k in from until instructions.size) {
        val ins = instructions[k]
        val regs = registersOf(ins)
        if (register !in regs) continue
        return ins.opcode.setsRegister() && ins is OneRegisterInstruction &&
            ins.registerA == register && regs.count { it == register } == 1
    }
    return true
}

/** The literal [register] holds at [index], when it was set by a plain const in straight-line code. */
private fun constantBefore(instructions: List<Instruction>, index: Int, register: Int): Int? {
    for (k in index - 1 downTo 0) {
        val ins = instructions[k]
        if (register !in registersOf(ins)) continue
        if (ins.opcode != Opcode.CONST_4 && ins.opcode != Opcode.CONST_16) return null
        if ((ins as OneRegisterInstruction).registerA != register) return null
        return (ins as NarrowLiteralInstruction).narrowLiteral
    }
    return null
}

private fun literalSmali(register: Int, literal: Int) =
    if (register < 16 && literal in -8..7) "const/4 v$register, $literal" else "const/16 v$register, $literal"

private fun constSmali(register: Int, value: Boolean) =
    (if (register < 16) "const/4" else "const/16") + " v$register, 0x" + (if (value) "1" else "0")

private fun Instruction.stringRef(): String? =
    ((this as? ReferenceInstruction)?.reference as? StringReference)?.string

private fun Instruction.preferenceCall(name: String?): MethodReference? {
    if (opcode != Opcode.INVOKE_VIRTUAL) return null
    val ref = (this as ReferenceInstruction).reference as? MethodReference ?: return null
    if (ref.definingClass != SHARED_PREFERENCES_MANAGER) return null
    if (ref.parameterTypes.map { it.toString() } != listOf("Ljava/lang/String;", "Z")) return null
    if (name != null && ref.name != name) return null
    return ref
}

/**
 * Indexes of SharedPreferencesManager (String, Z) calls whose key register holds [key], with the
 * register of the boolean argument. Straight-line tracking of const-string loads; that is how the
 * key reaches every call site in Brave.
 */
private fun preferenceCalls(instructions: List<Instruction>, key: String, name: String?): List<Pair<Int, Int>> {
    val strings = HashMap<Int, String>()
    val out = ArrayList<Pair<Int, Int>>()
    instructions.forEachIndexed { index, ins ->
        ins.preferenceCall(name)?.let {
            val regs = registersOf(ins)
            if (regs.size == 3 && strings[regs[1]] == key) out += index to regs[2]
        }
        val s = ins.stringRef()
        if (s != null && ins is OneRegisterInstruction) strings[ins.registerA] = s
        else if (ins.opcode.setsRegister() && ins is OneRegisterInstruction) {
            strings.remove(ins.registerA)
            if (ins.opcode.setsWideRegister()) strings.remove(ins.registerA + 1)
        }
    }
    return out
}

@Suppress("unused")
val braveChromeLookPatch: BytecodePatch = bytecodePatch(
    name = "Brave Chrome-like look",
    description = "Makes Brave look like stock Chrome: moves Brave's purple-tinted palette onto " +
        "Chromium's grays and Google blue, turns Material You dynamic colors on by default " +
        "(Android 12+), keeps the toolbar at the top by default and hides the Brave Rewards " +
        "button. Every default can still be changed in Brave's settings afterwards. Don't " +
        "combine with Brave AMOLED theme.",
    default = false,
) {
    compatibleWith(*chromeLookCompatibilities().toTypedArray())
    dependsOn(braveChromeLookResourcePatch)

    booleanOption(
        key = "recolor",
        default = true,
        title = "Chromium colors",
        description = "Move Brave's tinted grays and blurple accents onto Chromium's grays and Google blue.",
    )
    booleanOption(
        key = "recolorIcons",
        default = false,
        title = "Recolor icons too",
        description = "Also recolor hard-coded colors in vector icons (Brave's purple glyphs become blue). " +
            "Brave's orange logo is kept either way.",
    )
    val dynamicColors by booleanOption(
        key = "dynamicColors",
        default = true,
        title = "Material You by default",
        description = "Follow the wallpaper colors like Chrome does on Android 12+ (Appearance > Dynamic colors).",
    )
    val topToolbar by booleanOption(
        key = "topToolbar",
        default = true,
        title = "Top toolbar by default",
        description = "Start with the bottom toolbar off, like Chrome (Appearance > Bottom toolbar).",
    )
    val hideRewards by booleanOption(
        key = "hideRewardsIcon",
        default = true,
        title = "Hide the Brave Rewards button",
        description = "Start with the Rewards button in the address bar hidden (Appearance > Show Brave Rewards icon).",
    )

    execute {
        val report = ArrayList<String>()

        /** Gives every read of [key] the default [value]; returns the number of call sites changed. */
        fun overrideDefault(key: String, value: Boolean): Int {
            var count = 0
            classDefForEach { classDef ->
                classDef.methods.forEach methods@{ method ->
                    val impl = method.implementation ?: return@methods
                    if (impl.instructions.none { it.stringRef() == key }) return@methods
                    val mutable = mutableClassDefBy(classDef).methods.first {
                        it.name == method.name && it.parameterTypes == method.parameterTypes && it.returnType == method.returnType
                    }
                    val instructions = mutable.implementation!!.instructions.toList()
                    val sites = preferenceCalls(instructions, key, "readBoolean")
                    for ((index, register) in sites.sortedByDescending { it.first }) {
                        if (!clobberable(instructions, index + 1, register)) {
                            // The register is read again later: put its constant back after the call.
                            val literal = constantBefore(instructions, index, register) ?: continue
                            val after = if (instructions.getOrNull(index + 1)?.opcode == Opcode.MOVE_RESULT) index + 2 else index + 1
                            if ((instructions.getOrNull(index + 1) as? OneRegisterInstruction)?.registerA == register &&
                                instructions[index + 1].opcode == Opcode.MOVE_RESULT
                            ) continue
                            mutable.addInstructions(after, literalSmali(register, literal))
                        }
                        mutable.addInstructions(index, constSmali(register, value))
                        count++
                    }
                }
            }
            return count
        }

        if (dynamicColors != false) {
            val n = overrideDefault(DYNAMIC_COLORS_KEY, true)
            report += "dynamic colors on ($n)"
        }

        if (topToolbar != false) {
            val n = overrideDefault(BOTTOM_TOOLBAR_KEY, false)
            // First launch stores "enabled" for every phone screen; store "disabled" instead.
            var firstRun = 0
            classDefForEach { classDef ->
                classDef.methods.forEach methods@{ method ->
                    if (method.returnType != "Z" || method.parameterTypes.isNotEmpty()) return@methods
                    val impl = method.implementation ?: return@methods
                    val strings = impl.instructions.mapNotNull { it.stringRef() }
                    if (BOTTOM_TOOLBAR_FIRST_RUN_KEY !in strings || BOTTOM_TOOLBAR_KEY !in strings) return@methods
                    val mutable = mutableClassDefBy(classDef).methods.first {
                        it.name == method.name && it.parameterTypes == method.parameterTypes && it.returnType == method.returnType
                    }
                    val instructions = mutable.implementation!!.instructions.toList()
                    val writes = preferenceCalls(instructions, BOTTOM_TOOLBAR_KEY, null)
                        .filter { (index, _) -> (instructions[index] as ReferenceInstruction).reference.let { it as MethodReference }.name != "readBoolean" }
                    val (index, register) = writes.lastOrNull() ?: return@methods
                    mutable.addInstructions(index, constSmali(register, false))
                    firstRun++
                }
            }
            report += "top toolbar ($n reads, $firstRun first-run)"
        }

        if (hideRewards != false) {
            val n = overrideDefault(REWARDS_ICON_KEY, false)
            report += "rewards button hidden ($n)"
        }

        println("[Chrome look] " + report.joinToString("; "))
    }
}
