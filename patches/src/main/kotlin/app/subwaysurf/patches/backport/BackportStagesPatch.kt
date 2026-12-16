package app.subwaysurf.patches.backport

import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.rawResourcePatch
import app.morphe.patcher.patch.stringOption
import java.io.File

private const val DONOR_DESCRIPTION = "Path to a newer Subway Surfers APK (.apk, or a split bundle .apks/.xapk/.apkm, " +
    "or an extracted APK folder). Can be the same file as for Backport Characters."
private const val REMOTE_DESCRIPTION = "Optional. Folder of the donor's remote bundles, either as .bundle files or as a " +
    "UnityCache \"Shared\" folder copied from a device running the newer version. Bundles found there are put inside " +
    "the APK; the rest are downloaded from SYBO's CDN at runtime."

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
    // Backported stages' sky effects need the newer parenting (see ThemeEffectWorldRotationPatch).
    dependsOn(subwayThemeEffectsKeepWorldRotationPatch)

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
