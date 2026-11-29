package app.subwaysurfcity.patches.offline

import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.rawResourcePatch
import app.subwaysurf.patches.backport.MetadataStrings
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites
import app.subwaysurfcity.patches.shared.Constants.COMPATIBILITY_SUBWAYSURF_CITY
import app.subwaysurfcity.patches.shared.Constants.LIB

/**
 * - ForceUpdateBootstrapper: the "update required" prompt is never shown.
 * - AppValidBootstrapper: the app status (signature, version, package checks) always reads as valid, so the
 *   re-signed APK is treated like the store build.
 */
private val SITES = linkedMapOf(
    "2.2.1" to listOf(
        NativeSite("ForceUpdateBootstrapper.Execute: never prompt for an update", "68060034a00a40f9e203803de00700b4", 0, "33000014"),
        NativeSite("AppStatusBootstrapExtensions.SetAppStatus: always valid", "f303012af40300aa2801003700ac00d0", 0, "f3031f2a"),
    ),
)

/** SYBO.Tower's remote gamedata hosts, swapped for same-length names that cannot resolve. */
private val TOWER_HOSTS = mapOf(
    "manifest.tower.sybo.net" to "manifest.towerx.invalid",
    "gamedata.tower.sybo.net" to "gamedata.towerx.invalid",
    "gamedata-reference.tower.sybo.net" to "gamedata-reference.towerx.invalid",
)

private const val META_HOST = "subwaycity.prod.sybo.net"
private const val META_BLOCKED = "subwaycity.prodx.invalid"

/** Files in the APK that name the meta server (login, cloud save, version checks, analytics). */
private val META_FILES = listOf(
    "assets/settings/generated/meta.environment.json",
    "assets/settings/sybo.analytics.project.json",
    "assets/tower/client/manifest.json",
)

private const val PING_FILE = "assets/settings/sybo.network.connection.listener.json"

/** Android's own connectivity check; answers 204, which the game's HTTP check counts as success. */
private const val PING_URL = "https://connectivitycheck.gstatic.com/generate_204"

@Suppress("unused")
val subwayCityOfflinePatch = rawResourcePatch(
    name = "Subway Surfers City Offline",
    description = "Stops the game from checking for updates and from talking to SYBO's game servers: no " +
        "\"update required\" prompt, the gamedata inside the APK is always used (including anything other patches " +
        "changed), and login, cloud save and analytics are switched off. Downloadable content still comes from " +
        "SYBO's CDN while online, and the game plays offline once it has it.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF_CITY)

    val blockMetaServer by booleanOption(
        key = "blockMetaServer",
        default = true,
        title = "Block the game server",
        description = "Point the login / profile / cloud save server at an address that cannot resolve, so the game " +
            "always runs in its offline mode. Turn off to keep online features (and the server's version check).",
    )

    execute {
        applyNativeSites(get(LIB, true), SITES)

        val metadata = get("assets/bin/Data/Managed/Metadata/global-metadata.dat", true)
        val bytes = metadata.readBytes()
        val hosts = if (blockMetaServer != false) TOWER_HOSTS + mapOf("https://$META_HOST" to "https://$META_BLOCKED") else TOWER_HOSTS
        val done = MetadataStrings.replace(bytes, hosts)
        require(done.size == hosts.size) { "Server names not found in global-metadata.dat: ${hosts.keys - done.toSet()}" }
        metadata.writeBytes(bytes)

        if (blockMetaServer != false) {
            for (path in META_FILES) {
                val file = get(path, true)
                if (!file.isFile) continue
                file.writeText(file.readText().replace(META_HOST, META_BLOCKED))
            }
            // The connectivity check pings the meta server; keep it working so content can still download.
            val ping = get(PING_FILE, true)
            if (ping.isFile) {
                ping.writeText(ping.readText().replace(Regex("\"PingHost\"\\s*:\\s*\"[^\"]*\""), "\"PingHost\": \"$PING_URL\""))
            }
        }
    }
}
