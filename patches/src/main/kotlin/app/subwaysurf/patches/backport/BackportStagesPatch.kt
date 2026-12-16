package app.subwaysurf.patches.backport

import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.rawResourcePatch
import app.morphe.patcher.patch.stringOption
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites
import java.io.File

private const val DONOR_DESCRIPTION = "Path to a newer Subway Surfers APK (.apk, or a split bundle .apks/.xapk/.apkm, " +
    "or an extracted APK folder). Can be the same file as for Backport Characters."
private const val REMOTE_DESCRIPTION = "Optional. Folder of the donor's remote bundles, either as .bundle files or as a " +
    "UnityCache \"Shared\" folder copied from a device running the newer version. Bundles found there are put inside " +
    "the APK; the rest are downloaded from SYBO's CDN at runtime."

// Backported sky effects (the North Pole aurora) turned with the runner on every lane change.
//
// CharacterEffectsController.AddThemeEffects spawns each theme effect under the character's effects root and
// calls Initialize(thatRoot). In 3.42.2, ThemeEffectFollowPlayerZOnly.Initialize then does
// `transform.parent = root`, so the effect inherits the character's rotation. Its UpdateEffect only rewrites
// the world position each frame (fixed X/Y, the runner's Z plus an offset), so the aurora stayed in place but
// swung around as the character leaned. 3.72+ no longer parents these effects to the character. Here
// Initialize unparents the effect instead (`transform.parent = null`); it still follows the run along Z and is
// still destroyed with the theme (RemoveOldThemeEffects keeps its own list of what it spawned).
private val STEADY_SKY_EFFECTS = linkedMapOf(
    "3.42.2" to listOf(
        // ... mov x1, x20 ; mov x2, xzr ; bl Transform.set_parent  ->  mov x1, xzr
        NativeSite(
            "ThemeEffectFollowPlayerZOnly.Initialize",
            "e00313aae1031faa6006142d62aa00bd2b321094200300b4e10314aae2031faaa7d97894",
            24,
            "e1031faa",
        ),
    ),
)

@Suppress("unused")
val subwayBackportStagesPatch = rawResourcePatch(
    name = "Subway Surfers Backport Stages",
    description = "Adds the stages (world tour cities) of a newer version of Subway Surfers: their gamedata, their " +
        "Addressables entries and the theme bundles shipped inside the newer APK, with each stage's own song. " +
        "Pick a stage with Stage Selector. Needs the newer APK as the donor.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF_3_42_2)
    dependsOn(subwayBuiltinGamedataOnlyPatch)

    val donorPath by stringOption(key = "donorApk", title = "Donor APK", description = DONOR_DESCRIPTION, required = true)
    val stages by stringOption(
        key = "stages",
        default = "all",
        title = "Stages",
        description = "Comma-separated city ids from the donor's cities.json (for example \"osaka,rome\"), or \"all\" " +
            "for every stage this version does not have.",
    )
    val builtinOverRemote by booleanOption(
        key = "builtinOverRemote",
        default = true,
        title = "Prefer the donor's built-in stages",
        description = "For stages this version would download (for example Las Vegas), use the copy built into the " +
            "donor APK instead, so they also work offline.",
    )
    val remoteBundlesDir by stringOption(key = "remoteBundlesDir", title = "Downloaded bundles folder", description = REMOTE_DESCRIPTION)
    val updateLocalization by booleanOption(
        key = "updateLocalization",
        default = true,
        title = "Use the donor's text",
        description = "Use the donor's localization tables so the new stage names show up.",
    )

    execute {
        DonorApk(File(donorPath ?: error("Set the donorApk option"))).use { donor ->
            val result = StageBackporter(
                target = PatchedApkFiles { path -> get(path, true) },
                donor = donor,
                log = { println("[backport-stages] $it") },
                remoteBundles = remoteBundlesDir?.takeIf { it.isNotBlank() }?.let(::File),
                updateLocalization = updateLocalization ?: true,
            ).run(
                stages.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() },
                builtinOverRemote = builtinOverRemote ?: true,
                songs = false,
            )
            println("[backport-stages] New stages: ${result.stages.joinToString()}")
            if (result.replaced.isNotEmpty()) println("[backport-stages] Now built in: ${result.replaced.joinToString()}")
        }
        // Keep backported sky effects (the North Pole aurora) from turning with the runner; see STEADY_SKY_EFFECTS.
        applyNativeSites(get("lib/arm64-v8a/libil2cpp.so", true), STEADY_SKY_EFFECTS)
        println("[backport-stages] Sky effects no longer turn with the runner")
    }
}

@Suppress("unused")
val subwayBackportMusicPatch = rawResourcePatch(
    name = "Subway Surfers Backport Music",
    description = "Adds the boombox songs of a newer version of Subway Surfers to the boombox in Settings: their " +
        "Addressables entries and any song bundles shipped inside the newer APK. Needs the newer APK as the donor.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF_3_42_2)
    dependsOn(subwayBuiltinGamedataOnlyPatch)

    val donorPath by stringOption(key = "donorApk", title = "Donor APK", description = DONOR_DESCRIPTION, required = true)
    val remoteBundlesDir by stringOption(key = "remoteBundlesDir", title = "Downloaded bundles folder", description = REMOTE_DESCRIPTION)
    val updateLocalization by booleanOption(
        key = "updateLocalization",
        default = true,
        title = "Use the donor's text",
        description = "Use the donor's localization tables so the new song titles show up.",
    )

    execute {
        DonorApk(File(donorPath ?: error("Set the donorApk option"))).use { donor ->
            val result = StageBackporter(
                target = PatchedApkFiles { path -> get(path, true) },
                donor = donor,
                log = { println("[backport-music] $it") },
                remoteBundles = remoteBundlesDir?.takeIf { it.isNotBlank() }?.let(::File),
                updateLocalization = updateLocalization ?: true,
            ).run(listOf("none"), builtinOverRemote = false, songs = true)
            println("[backport-music] New songs: ${result.songs.size}")
        }
    }
}
