package app.subwaysurfcity.patches.backport

import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.rawResourcePatch
import app.morphe.patcher.patch.stringOption
import app.subwaysurf.patches.backport.DonorApk
import app.subwaysurf.patches.backport.PatchedApkFiles
import app.subwaysurfcity.patches.offline.subwayCityOfflinePatch
import app.subwaysurfcity.patches.shared.Constants.COMPATIBILITY_SUBWAYSURF_CITY
import java.io.File

@Suppress("unused")
val subwayCityBackportSkinsPatch = rawResourcePatch(
    name = "Subway Surfers City Backport Skins",
    description = "Adds surfer skins from a newer Subway Surfers City (2.5.0, the last version on the same Unity " +
        "version): their configs, gamedata and Addressables entries. The skins' models download from SYBO's CDN " +
        "like the game's own remote skins. Use with Unlock All to own them. Needs the newer APK as the donor.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF_CITY)
    dependsOn(subwayCityOfflinePatch)

    val donorPath by stringOption(
        key = "donorApk",
        title = "Donor APK",
        description = "Path to Subway Surfers City 2.5.0 (.apk, or a split bundle .apks/.xapk/.apkm, or an extracted " +
            "APK folder). Versions on Unity 6 (2.7.0 and later) can't be used.",
        required = true,
    )
    val skins by stringOption(
        key = "skins",
        default = "all",
        title = "Skins",
        description = "Comma-separated skin names as in the donor's SurferSkinConfig_<name> (for example " +
            "\"Jake_RetroNeon,Tricky_BGirl\"), or \"all\".",
    )
    val replaceSurferBundles by booleanOption(
        key = "replaceSurferBundles",
        default = false,
        title = "Also skins that need a surfer's newer main bundle (experimental)",
        description = "A few skins (Zara, Prince K, one Ash skin) use assets that only the donor's copy of that " +
            "surfer's main bundle has. This switches those surfers to the donor's bundle so the skins can be added.",
    )
    val updateLocalization by booleanOption(
        key = "updateLocalization",
        default = true,
        title = "Use the donor's text",
        description = "Use the donor's localization tables so the new skin names show up.",
    )
    val remoteBundlesDir by stringOption(
        key = "remoteBundlesDir",
        title = "Downloaded bundles folder",
        description = "Optional. Folder of the donor's remote bundles (.bundle files or a UnityCache \"Shared\" " +
            "folder). Bundles found there are put inside the APK; the rest download from SYBO's CDN.",
    )

    execute {
        val donorFile = File(donorPath ?: error("Set the donorApk option"))
        DonorApk(donorFile).use { donor ->
            SkinBackporter(
                target = PatchedApkFiles { path -> get(path, true) },
                donor = donor,
                log = { println("[backport] $it") },
                remoteBundles = remoteBundlesDir?.takeIf { it.isNotBlank() }?.let(::File),
                updateLocalization = updateLocalization ?: true,
                replaceSurferBundles = replaceSurferBundles ?: false,
            ).run(skins.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() })
        }
    }
}
