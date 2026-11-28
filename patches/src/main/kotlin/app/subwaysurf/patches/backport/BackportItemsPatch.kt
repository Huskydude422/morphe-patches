package app.subwaysurf.patches.backport

import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.rawResourcePatch
import app.morphe.patcher.patch.stringOption
import java.io.File

@Suppress("unused")
val subwayBackportItemsPatch = rawResourcePatch(
    name = "Subway Surfers Backport Boards and Profile Items",
    description = "Adds hoverboards (with their upgrades), profile portraits and profile frames from a newer version " +
        "of Subway Surfers: their gamedata and shop products, their Addressables entries and the bundles shipped " +
        "inside the newer APK. Needs the newer APK as the donor.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF_3_42_2)
    dependsOn(subwayBuiltinGamedataOnlyPatch)

    val donorPath by stringOption(
        key = "donorApk",
        title = "Donor APK",
        description = "Path to a newer Subway Surfers APK (.apk, or a split bundle .apks/.xapk/.apkm, or an extracted " +
            "APK folder) to take the boards and profile items from. Can be the same file as for Backport Characters.",
        required = true,
    )
    val boards by stringOption(
        key = "boards",
        default = "all",
        title = "Boards",
        description = "Comma-separated board ids from the donor's boards.json (for example \"zapline,arenaRider\"), " +
            "\"all\" for every board this version does not have, or \"none\" to skip boards.",
    )
    val profileItems by booleanOption(
        key = "profileItems",
        default = true,
        title = "Profile portraits and frames",
        description = "Add every profile portrait, frame and background this version does not have.",
    )
    val newUpgrades by booleanOption(
        key = "newUpgrades",
        default = true,
        title = "Also add new board upgrades",
        description = "Also add upgrades the donor has for boards this version already has. Those boards then use " +
            "the donor's models for all their upgrades.",
    )
    val showInBoardScreen by booleanOption(
        key = "showInBoardScreen",
        default = true,
        title = "Show in the board screen",
        description = "List the backported boards in the board screen permanently. Otherwise they only appear once " +
            "owned, like this version's limited boards.",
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

    execute {
        DonorApk(File(donorPath ?: error("Set the donorApk option"))).use { donor ->
            val result = ItemBackporter(
                target = PatchedApkFiles { path -> get(path, true) },
                donor = donor,
                log = { println("[backport-items] $it") },
                remoteBundles = remoteBundlesDir?.takeIf { it.isNotBlank() }?.let(::File),
                updateLocalization = updateLocalization ?: true,
                addNewUpgrades = newUpgrades ?: true,
                showInBoardScreen = showInBoardScreen ?: true,
            ).run(
                boards.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() },
                profileItems ?: true,
            )
            println("[backport-items] Boards: ${result.boards.size}, upgrades: ${result.upgrades.size}, profile items: ${result.profileItems.size}")
        }
    }
}
