package app.morphe.patches.offline

import app.attackhole.patches.shared.Constants.COMPATIBILITY_ATTACK_HOLE
import app.morphe.patcher.extensions.InstructionExtensions.instructionsOrNull
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.BytecodePatch
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.ResourcePatch
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patches.videowallpaper.VIDEO_WALLPAPER_COMPATIBILITY
import app.subwaysurf.patches.shared.Constants.COMPATIBILITY_SUBWAYSURF
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites
import app.subwaysurfcity.patches.shared.Constants.COMPATIBILITY_SUBWAYSURF_CITY
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction35c
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction3rc
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import org.w3c.dom.Element

/*
 * "Offline network": the app gets no network permissions at all, yet every way it can ask
 * "am I online?" answers "yes, on Wi-Fi".
 *
 * 1. Manifest: INTERNET, ACCESS_NETWORK_STATE, ACCESS_WIFI_STATE, CHANGE_NETWORK_STATE,
 *    CHANGE_WIFI_STATE, CHANGE_WIFI_MULTICAST_STATE, NEARBY_WIFI_DEVICES and Google push (C2DM)
 *    are removed. Without INTERNET the kernel refuses every socket, so nothing can reach the network.
 *
 * 2. Java/Kotlin (every class of the app, SDKs included): every call to ConnectivityManager,
 *    NetworkInfo, NetworkCapabilities, WifiManager, WifiInfo, TelephonyManager data state and
 *    InetAddress.isReachable is redirected to OfflineNetwork in the extension, which answers with
 *    a connected Wi-Fi network named "HomeWiFi" and never touches the real (now forbidden) services.
 *    Network callbacks get onAvailable / onCapabilitiesChanged. This also covers Unity's
 *    Application.internetReachability, which Unity reads through com.unity3d.player.NetworkConnectivity.
 *
 * 3. IL2CPP (the games' own C# checks, which ping a server and would fail without INTERNET):
 *    - Subway Surfers / Subway Surfers City: SYBO.Network.Connection.NetworkConnectionListener
 *      (DNS + HTTP pings) always stores and reports IsInternetAvailable = true and
 *      CurrentNetworkStatus = ConnectedToWIFI (1).
 *    - Attack Hole: ConnectivityManager.SetNetworkState (the "no connection" panel) always gets true.
 *
 * Subway Surfers games, "Online when available" (default on): steps 1 and 2 are skipped, so the
 * permissions and Android's real connection state stay, and the game can still reach SYBO's CDN to
 * download content whenever the device really is online. Step 3 still applies: the game's own
 * check always says "online", so nothing is locked behind an offline popup when the device has no
 * connection (requests simply fail quietly then).
 */

private const val EXTENSION_CLASS = "Lapp/morphe/extension/offline/OfflineNetwork;"
private const val LIB = "lib/arm64-v8a/libil2cpp.so"

private val NETWORK_PERMISSIONS = setOf(
    "android.permission.INTERNET",
    "android.permission.CHANGE_NETWORK_STATE",
    "android.permission.CHANGE_WIFI_STATE",
    "android.permission.CHANGE_WIFI_MULTICAST_STATE",
    "android.permission.NEARBY_WIFI_DEVICES",
    "com.google.android.c2dm.permission.RECEIVE",
)

private val NETWORK_STATE_PERMISSIONS = setOf(
    "android.permission.ACCESS_NETWORK_STATE",
    "android.permission.ACCESS_WIFI_STATE",
)

/** Packages where "Online when available" applies. */
private val ONLINE_WHEN_AVAILABLE_PACKAGES = setOf(
    COMPATIBILITY_SUBWAYSURF.packageName,
    COMPATIBILITY_SUBWAYSURF_CITY.packageName,
)

private val PERMISSION_TAGS = setOf("uses-permission", "uses-permission-sdk-23", "uses-permission-sdk-m")

/** "owner->name(params)return" of every framework call that is redirected. */
private val REDIRECTED_CALLS = setOf(
    "Landroid/net/ConnectivityManager;->getActiveNetworkInfo()Landroid/net/NetworkInfo;",
    "Landroid/net/ConnectivityManager;->getNetworkInfo(I)Landroid/net/NetworkInfo;",
    "Landroid/net/ConnectivityManager;->getNetworkInfo(Landroid/net/Network;)Landroid/net/NetworkInfo;",
    "Landroid/net/ConnectivityManager;->getAllNetworkInfo()[Landroid/net/NetworkInfo;",
    "Landroid/net/ConnectivityManager;->getActiveNetwork()Landroid/net/Network;",
    "Landroid/net/ConnectivityManager;->getAllNetworks()[Landroid/net/Network;",
    "Landroid/net/ConnectivityManager;->getNetworkCapabilities(Landroid/net/Network;)Landroid/net/NetworkCapabilities;",
    "Landroid/net/ConnectivityManager;->getLinkProperties(Landroid/net/Network;)Landroid/net/LinkProperties;",
    "Landroid/net/ConnectivityManager;->isActiveNetworkMetered()Z",
    "Landroid/net/ConnectivityManager;->getRestrictBackgroundStatus()I",
    "Landroid/net/ConnectivityManager;->getBackgroundDataSetting()Z",
    "Landroid/net/ConnectivityManager;->isDefaultNetworkActive()Z",
    "Landroid/net/ConnectivityManager;->bindProcessToNetwork(Landroid/net/Network;)Z",
    "Landroid/net/ConnectivityManager;->registerDefaultNetworkCallback(Landroid/net/ConnectivityManager\$NetworkCallback;)V",
    "Landroid/net/ConnectivityManager;->registerDefaultNetworkCallback(Landroid/net/ConnectivityManager\$NetworkCallback;Landroid/os/Handler;)V",
    "Landroid/net/ConnectivityManager;->registerNetworkCallback(Landroid/net/NetworkRequest;Landroid/net/ConnectivityManager\$NetworkCallback;)V",
    "Landroid/net/ConnectivityManager;->registerNetworkCallback(Landroid/net/NetworkRequest;Landroid/net/ConnectivityManager\$NetworkCallback;Landroid/os/Handler;)V",
    "Landroid/net/ConnectivityManager;->registerNetworkCallback(Landroid/net/NetworkRequest;Landroid/app/PendingIntent;)V",
    "Landroid/net/ConnectivityManager;->requestNetwork(Landroid/net/NetworkRequest;Landroid/net/ConnectivityManager\$NetworkCallback;)V",
    "Landroid/net/ConnectivityManager;->requestNetwork(Landroid/net/NetworkRequest;Landroid/net/ConnectivityManager\$NetworkCallback;Landroid/os/Handler;)V",
    "Landroid/net/ConnectivityManager;->requestNetwork(Landroid/net/NetworkRequest;Landroid/net/ConnectivityManager\$NetworkCallback;I)V",
    "Landroid/net/ConnectivityManager;->requestNetwork(Landroid/net/NetworkRequest;Landroid/net/ConnectivityManager\$NetworkCallback;Landroid/os/Handler;I)V",
    "Landroid/net/ConnectivityManager;->requestNetwork(Landroid/net/NetworkRequest;Landroid/app/PendingIntent;)V",
    "Landroid/net/ConnectivityManager;->unregisterNetworkCallback(Landroid/net/ConnectivityManager\$NetworkCallback;)V",
    "Landroid/net/ConnectivityManager;->unregisterNetworkCallback(Landroid/app/PendingIntent;)V",
    "Landroid/net/NetworkInfo;->isConnected()Z",
    "Landroid/net/NetworkInfo;->isConnectedOrConnecting()Z",
    "Landroid/net/NetworkInfo;->isAvailable()Z",
    "Landroid/net/NetworkInfo;->isRoaming()Z",
    "Landroid/net/NetworkInfo;->isFailover()Z",
    "Landroid/net/NetworkInfo;->getType()I",
    "Landroid/net/NetworkInfo;->getTypeName()Ljava/lang/String;",
    "Landroid/net/NetworkInfo;->getSubtype()I",
    "Landroid/net/NetworkInfo;->getSubtypeName()Ljava/lang/String;",
    "Landroid/net/NetworkInfo;->getState()Landroid/net/NetworkInfo\$State;",
    "Landroid/net/NetworkInfo;->getDetailedState()Landroid/net/NetworkInfo\$DetailedState;",
    "Landroid/net/NetworkInfo;->getExtraInfo()Ljava/lang/String;",
    "Landroid/net/NetworkCapabilities;->hasCapability(I)Z",
    "Landroid/net/NetworkCapabilities;->hasTransport(I)Z",
    "Landroid/net/NetworkCapabilities;->getLinkDownstreamBandwidthKbps()I",
    "Landroid/net/NetworkCapabilities;->getLinkUpstreamBandwidthKbps()I",
    "Landroid/net/NetworkCapabilities;->getSignalStrength()I",
    "Landroid/net/wifi/WifiManager;->isWifiEnabled()Z",
    "Landroid/net/wifi/WifiManager;->getWifiState()I",
    "Landroid/net/wifi/WifiManager;->getConnectionInfo()Landroid/net/wifi/WifiInfo;",
    "Landroid/net/wifi/WifiManager;->getDhcpInfo()Landroid/net/DhcpInfo;",
    "Landroid/net/wifi/WifiManager;->getScanResults()Ljava/util/List;",
    "Landroid/net/wifi/WifiManager;->getConfiguredNetworks()Ljava/util/List;",
    "Landroid/net/wifi/WifiManager;->startScan()Z",
    "Landroid/net/wifi/WifiManager;->isScanAlwaysAvailable()Z",
    "Landroid/net/wifi/WifiInfo;->getSSID()Ljava/lang/String;",
    "Landroid/net/wifi/WifiInfo;->getBSSID()Ljava/lang/String;",
    "Landroid/net/wifi/WifiInfo;->getRssi()I",
    "Landroid/net/wifi/WifiInfo;->getLinkSpeed()I",
    "Landroid/net/wifi/WifiInfo;->getFrequency()I",
    "Landroid/net/wifi/WifiInfo;->getNetworkId()I",
    "Landroid/net/wifi/WifiInfo;->getIpAddress()I",
    "Landroid/net/wifi/WifiInfo;->getMacAddress()Ljava/lang/String;",
    "Landroid/net/wifi/WifiInfo;->getSupplicantState()Landroid/net/wifi/SupplicantState;",
    "Landroid/net/wifi/WifiInfo;->getHiddenSSID()Z",
    "Landroid/telephony/TelephonyManager;->getDataState()I",
    "Landroid/telephony/TelephonyManager;->isDataEnabled()Z",
    "Ljava/net/InetAddress;->isReachable(I)Z",
    "Ljava/net/InetAddress;->isReachable(Ljava/net/NetworkInterface;II)Z",)

private val NATIVE_SITES = mapOf(
    COMPATIBILITY_SUBWAYSURF.packageName to linkedMapOf(
        "3.42.2" to listOf(
            NativeSite("NetworkConnectionListener.get_IsInternetAvailable: true", "fe4fbfa913e0413920579c97e003132a", 4, "33008052"),
            NativeSite("NetworkConnectionListener.set_IsInternetAvailable: store true", "fe57bea9f44f01a915e04139f30300aa3400001217579c97", 16, "34008052"),
            NativeSite("NetworkConnectionListener.get_CurrentNetworkStatus: Wi-Fi", "fe4fbfa9136040b993579c97e003132a", 4, "33008052"),
            NativeSite("NetworkConnectionListener.set_CurrentNetworkStatus: store Wi-Fi", "fe57bea9f44f01a9156040b9f30300aaf403012a8a579c97", 16, "34008052"),
        ),
    ),
    COMPATIBILITY_SUBWAYSURF_CITY.packageName to linkedMapOf(
        "2.2.1" to listOf(
            NativeSite("NetworkConnectionListener.get_IsInternetAvailable: true", "fe4fbfa913e04139eed1fa96e003132a", 4, "33008052"),
            NativeSite("NetworkConnectionListener.set_IsInternetAvailable: store true", "fe57bea9f44f01a915e04139f30300aa34000012e5d1fa96", 16, "34008052"),
            NativeSite("NetworkConnectionListener.get_CurrentNetworkStatus: Wi-Fi", "fe4fbfa9136040b9bdd2fa96e003132a", 4, "33008052"),
            NativeSite("NetworkConnectionListener.set_CurrentNetworkStatus: store Wi-Fi", "fe57bea9f44f01a9156040b9f30300aaf403012ab4d2fa96", 16, "34008052"),
        ),
    ),
    COMPATIBILITY_ATTACK_HOLE.packageName to linkedMapOf(
        "1.0.20" to listOf(
            // mov w20, w1 ; mov x19, x0 ; and w21, w1, #1  ->  mov w20, #1 ; mov x19, x0 ; mov w21, #1
            NativeSite(
                "ConnectivityManager.SetNetworkState: always connected",
                "f60f1df8f55301a9f37b02a9168300f0c8326139f403012af30300aa35000012",
                20,
                "34008052f30300aa35008052",
            ),
        ),
    ),
)

private val COMPATIBILITIES = arrayOf(
    COMPATIBILITY_ATTACK_HOLE,
    COMPATIBILITY_SUBWAYSURF,
    COMPATIBILITY_SUBWAYSURF_CITY,
    VIDEO_WALLPAPER_COMPATIBILITY,
)

private val offlineNetworkResourcePatch: ResourcePatch = resourcePatch(
    name = "Offline network resources",
    description = "Removes the network permissions and patches the games' own connection checks.",
    default = false,
) {
    compatibleWith(*COMPATIBILITIES)

    execute {
        val packageName = packageMetadata.packageName
        val keepState = offlineNetworkPatch.options["keepNetworkStatePermissions"].value == true
        val onlineWhenAvailable = packageName in ONLINE_WHEN_AVAILABLE_PACKAGES &&
            offlineNetworkPatch.options["onlineWhenAvailable"].value != false
        val remove = when {
            onlineWhenAvailable -> emptySet()
            keepState -> NETWORK_PERMISSIONS
            else -> NETWORK_PERMISSIONS + NETWORK_STATE_PERMISSIONS
        }

        val removed = mutableListOf<String>()
        if (remove.isNotEmpty()) document("AndroidManifest.xml").use { document ->
            val manifest = document.documentElement
            val nodes = manifest.childNodes
            (0 until nodes.length).map { nodes.item(it) }
                .filterIsInstance<Element>()
                .filter { it.tagName in PERMISSION_TAGS && it.getAttribute("android:name") in remove }
                .forEach {
                    removed += it.getAttribute("android:name")
                    manifest.removeChild(it)
                }
        }

        val sites = NATIVE_SITES[packageName]
        val lib = get(LIB)
        val version = if (sites != null && lib.isFile) applyNativeSites(lib, sites) else null

        println(
            "[Offline network] $packageName: " +
                (if (onlineWhenAvailable) "online when available, permissions kept" else "removed ${removed.distinct().joinToString()}") +
                (version?.let { "; patched the game's connection check ($it)" } ?: ""),
        )
    }
}

@Suppress("unused")
val offlineNetworkPatch: BytecodePatch = bytecodePatch(
    name = "Offline network",
    description = "Removes every network permission (the app can no longer reach the internet) and makes " +
        "the app always believe it is connected to Wi-Fi, whichever way it checks: Android's connectivity " +
        "and Wi-Fi APIs (network type, capabilities, callbacks, Wi-Fi name / signal / IP), Unity's " +
        "internet reachability, and the games' own server pings. Online-only content (downloads, events, " +
        "cloud save, ads) still cannot load. For the Subway Surfers games, \"Online when available\" (on by " +
        "default) keeps the internet so CDN downloads still work while online, and only makes the game " +
        "always think it is online so it keeps playing when the device is offline.",
    default = false,
) {
    compatibleWith(*COMPATIBILITIES)
    dependsOn(offlineNetworkResourcePatch)
    extendWith("extensions/extension.mpe")

    booleanOption(
        key = "keepNetworkStatePermissions",
        default = false,
        title = "Keep network-state permissions",
        description = "Keep ACCESS_NETWORK_STATE and ACCESS_WIFI_STATE (internet stays blocked). Only turn this " +
            "on if the app crashes at start: native libraries can query the real connectivity service, which " +
            "throws without these permissions.",
        required = false,
    )

    booleanOption(
        key = "onlineWhenAvailable",
        default = true,
        title = "Online when available (Subway Surfers)",
        description = "Subway Surfers and Subway Surfers City only: keep the network permissions and the real " +
            "connection state, so content still downloads from SYBO's CDN while the device is online. The " +
            "game's own connection check still always says online, so it plays offline without offline " +
            "popups. Turn off to block the internet completely, as for the other apps.",
        required = false,
    )

    execute {
        if (packageMetadata.packageName in ONLINE_WHEN_AVAILABLE_PACKAGES && onlineWhenAvailableOption()) {
            println("[Offline network] online when available: Android's connectivity APIs left untouched")
            return@execute
        }

        var redirected = 0
        classDefForEach { classDef ->
            if (classDef.type.startsWith("Lapp/morphe/extension/")) return@classDefForEach
            if (classDef.methods.none { it.callsRedirected() }) return@classDefForEach

            mutableClassDefBy(classDef).methods.forEach { method ->
                val instructions = method.instructionsOrNull?.toList() ?: return@forEach
                instructions.forEachIndexed { index, instruction ->
                    val call = instruction.redirectedCall() ?: return@forEachIndexed
                    val descriptor = "(${call.definingClass}${call.parameterTypes.joinToString("")})${call.returnType}"
                    val target = "$EXTENSION_CLASS->${call.name}$descriptor"
                    val smali = when (instruction) {
                        is Instruction35c -> {
                            val registers = listOf(
                                instruction.registerC,
                                instruction.registerD,
                                instruction.registerE,
                                instruction.registerF,
                                instruction.registerG,
                            ).take(instruction.registerCount)
                            "invoke-static {${registers.joinToString { "v$it" }}}, $target"
                        }
                        is Instruction3rc -> {
                            val last = instruction.startRegister + instruction.registerCount - 1
                            "invoke-static/range {v${instruction.startRegister} .. v$last}, $target"
                        }
                        else -> return@forEachIndexed
                    }
                    method.replaceInstruction(index, smali)
                    redirected++
                }
            }
        }

        if (redirected == 0) throw PatchException("No network checks found to redirect")
        println("[Offline network] redirected $redirected network check call(s)")
    }
}

private fun onlineWhenAvailableOption() = offlineNetworkPatch.options["onlineWhenAvailable"].value != false

private fun Method.callsRedirected() = instructionsOrNull?.any { it.redirectedCall() != null } == true

private fun Instruction.redirectedCall(): MethodReference? {
    if (opcode != Opcode.INVOKE_VIRTUAL && opcode != Opcode.INVOKE_VIRTUAL_RANGE) return null
    val reference = (this as ReferenceInstruction).reference as? MethodReference ?: return null
    val key = "${reference.definingClass}->${reference.name}(${reference.parameterTypes.joinToString("")})${reference.returnType}"
    return if (key in REDIRECTED_CALLS) reference else null
}
