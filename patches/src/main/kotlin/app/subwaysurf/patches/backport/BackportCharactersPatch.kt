package app.subwaysurf.patches.backport

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.rawResourcePatch
import app.morphe.patcher.patch.stringOption
import java.io.File

internal val COMPATIBILITY_SUBWAYSURF_3_42_2 = Compatibility(
    name = "Subway Surfers",
    packageName = "com.kiloo.subwaysurf",
    appIconColor = 0xF9A825,
    targets = listOf(AppTarget(version = "3.42.2")),
)

/** Hosts of SYBO.Tower's remote gamedata, swapped for same-length names that cannot resolve. */
private val TOWER_HOSTS = mapOf(
    "manifest.tower.sybo.net" to "manifest.towerx.invalid",
    "gamedata.tower.sybo.net" to "gamedata.towerx.invalid",
    "gamedata-reference.tower.sybo.net" to "gamedata-reference.towerx.invalid",
)

@Suppress("unused")
val subwayBuiltinGamedataOnlyPatch = rawResourcePatch(
    name = "Subway Surfers Built-in Gamedata Only",
    description = "Stops the game from downloading gamedata (characters, products, events) from SYBO's servers, so the " +
        "gamedata inside the APK, including anything other patches changed, is what the game uses. " +
        "Character and board bundles still download from SYBO's CDN as usual.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF_3_42_2)

    execute {
        val file = get("assets/bin/Data/Managed/Metadata/global-metadata.dat", true)
        val bytes = file.readBytes()
        val done = MetadataStrings.replace(bytes, TOWER_HOSTS)
        require(done.size == TOWER_HOSTS.size) { "Tower hosts not found in global-metadata.dat: $done" }
        file.writeBytes(bytes)
    }
}

@Suppress("unused")
val subwayBackportCharactersPatch = rawResourcePatch(
    name = "Subway Surfers Backport Characters",
    description = "Adds characters from a newer version of Subway Surfers: their gamedata and shop products, their " +
        "Addressables entries and the bundles shipped inside the newer APK. Needs the newer APK as the donor.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF_3_42_2)
    dependsOn(subwayBuiltinGamedataOnlyPatch)

    val donorPath by stringOption(
        key = "donorApk",
        title = "Donor APK",
        description = "Path to a newer Subway Surfers APK (.apk, or a split bundle .apks/.xapk/.apkm, or an extracted " +
            "APK folder) to take the characters from.",
        required = true,
    )
    val characters by stringOption(
        key = "characters",
        default = "all",
        title = "Characters",
        description = "Comma-separated character ids from the donor's characters.json (for example \"lorcan,ace\"), " +
            "or \"all\" for every character this version does not have.",
    )
    val remoteBundlesDir by stringOption(
        key = "remoteBundlesDir",
        title = "Downloaded bundles folder",
        description = "Optional. Folder of the donor's remote bundles, either as .bundle files or as a UnityCache " +
            "\"Shared\" folder copied from a device running the newer version. Bundles found there are put inside " +
            "the APK; the rest are downloaded from SYBO's CDN at runtime.",
    )
    val updateLocalization by booleanOption(
        key = "updateLocalization",
        default = true,
        title = "Use the donor's text",
        description = "Use the donor's localization tables so backported names and descriptions show up.",
    )
    val showInCharacterScreen by booleanOption(
        key = "showInCharacterScreen",
        default = true,
        title = "Show in the character screen",
        description = "List the backported characters in the character screen permanently. Otherwise they only " +
            "appear once owned, like this version's limited characters.",
    )
    val newOutfits by booleanOption(
        key = "newOutfits",
        default = false,
        title = "Also add new outfits (experimental)",
        description = "Also add outfits that the donor has for characters this version already has. Their shared " +
            "character bundle comes from this version, so some new outfits may render incompletely.",
    )

    execute {
        val donorFile = File(donorPath ?: error("Set the donorApk option"))
        DonorApk(donorFile).use { donor ->
            val result = CharacterBackporter(
                target = PatchedApkFiles { path -> get(path, true) },
                donor = donor,
                log = { println("[backport] $it") },
                remoteBundles = remoteBundlesDir?.takeIf { it.isNotBlank() }?.let(::File),
                updateLocalization = updateLocalization ?: true,
                addNewOutfits = newOutfits ?: false,
                showInCharacterScreen = showInCharacterScreen ?: true,
            ).run(characters.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() })
            println("[backport] Characters: ${result.characters.joinToString()}")
            if (result.outfits.isNotEmpty()) println("[backport] Outfits: ${result.outfits.joinToString()}")
        }
    }
}
