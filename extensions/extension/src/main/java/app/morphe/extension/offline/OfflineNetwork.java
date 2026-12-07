package app.morphe.extension.offline;

import android.app.PendingIntent;
import android.net.ConnectivityManager;
import android.net.DhcpInfo;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.net.NetworkRequest;
import android.net.wifi.SupplicantState;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcel;
import android.telephony.TelephonyManager;
import android.util.Log;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Pretends the device is always on a working Wi-Fi network, without any network permission.
 *
 * The "Offline network" patch removes INTERNET / ACCESS_NETWORK_STATE / ACCESS_WIFI_STATE (and
 * friends) from the app and rewrites every call the app's own code makes to the connectivity,
 * Wi-Fi, telephony-data and reachability APIs into a call to the method of the same name here, with
 * the original receiver as the first argument. Nothing here touches the real system services, so
 * the missing permissions never cause a SecurityException, and every check answers "connected".
 *
 * Receivers may be null (the app passed us our own fake, or a value it got elsewhere); none of these
 * methods dereference them.
 */
@SuppressWarnings({"unused", "deprecation"})
public final class OfflineNetwork {
    private static final String TAG = "OfflineNetwork";

    /** Shown wherever an app reads the Wi-Fi name. */
    public static final String SSID = "HomeWiFi";
    private static final String BSSID = "a4:2b:b0:5e:13:37";
    private static final int NET_ID = 100;
    /** 192.168.1.100, in WifiInfo.getIpAddress()'s little-endian int form. */
    private static final int IP_ADDRESS = 100 << 24 | 1 << 16 | 168 << 8 | 192;
    private static final int GATEWAY = 1 << 24 | 1 << 16 | 168 << 8 | 192;

    private static final int TYPE_WIFI = 1;
    private static final int TRANSPORT_WIFI = 1;
    private static final int NET_CAPABILITY_CAPTIVE_PORTAL = 17;

    private static final Object LOCK = new Object();
    private static Network network;
    private static boolean networkMade;
    private static NetworkInfo networkInfo;
    private static boolean networkInfoMade;
    private static NetworkCapabilities capabilities;
    private static boolean capabilitiesMade;
    private static WifiInfo wifiInfo;
    private static boolean wifiInfoMade;

    /** Callbacks the app registered, so unregistering them never throws. */
    private static final Set<Object> CALLBACKS = Collections.newSetFromMap(new WeakHashMap<>());

    private OfflineNetwork() {
    }

    // region fake objects

    private static Network fakeNetwork() {
        synchronized (LOCK) {
            if (!networkMade) {
                networkMade = true;
                try {
                    if (Build.VERSION.SDK_INT >= 28) {
                        // getNetworkHandle() = netId << 32 | HANDLE_MAGIC (0xcafed00d).
                        network = Network.fromNetworkHandle(((long) NET_ID << 32) | 0xcafed00dL);
                    }
                } catch (Throwable t) {
                    Log.w(TAG, "fromNetworkHandle failed", t);
                }
                if (network == null) {
                    Parcel parcel = Parcel.obtain();
                    try {
                        parcel.writeInt(NET_ID);
                        parcel.setDataPosition(0);
                        network = Network.CREATOR.createFromParcel(parcel);
                    } catch (Throwable t) {
                        Log.w(TAG, "Could not create a Network", t);
                    } finally {
                        parcel.recycle();
                    }
                }
            }
            return network;
        }
    }

    private static NetworkInfo fakeNetworkInfo() {
        synchronized (LOCK) {
            if (!networkInfoMade) {
                networkInfoMade = true;
                // NetworkInfo.writeToParcel: type, subtype, typeName, subtypeName, state, detailedState,
                // isFailover, isAvailable, isRoaming, reason, extraInfo. Unchanged since Android 5.
                Parcel parcel = Parcel.obtain();
                try {
                    parcel.writeInt(TYPE_WIFI);
                    parcel.writeInt(0);
                    parcel.writeString("WIFI");
                    parcel.writeString("");
                    parcel.writeString(NetworkInfo.State.CONNECTED.name());
                    parcel.writeString(NetworkInfo.DetailedState.CONNECTED.name());
                    parcel.writeInt(0);
                    parcel.writeInt(1);
                    parcel.writeInt(0);
                    parcel.writeString(null);
                    parcel.writeString("\"" + SSID + "\"");
                    parcel.setDataPosition(0);
                    networkInfo = NetworkInfo.CREATOR.createFromParcel(parcel);
                } catch (Throwable t) {
                    Log.w(TAG, "NetworkInfo parcel failed, trying the constructor", t);
                } finally {
                    parcel.recycle();
                }
                if (networkInfo == null) {
                    try {
                        Constructor<NetworkInfo> constructor = NetworkInfo.class.getDeclaredConstructor(
                                int.class, int.class, String.class, String.class);
                        constructor.setAccessible(true);
                        NetworkInfo info = constructor.newInstance(TYPE_WIFI, 0, "WIFI", "");
                        Method setState = NetworkInfo.class.getDeclaredMethod("setDetailedState",
                                NetworkInfo.DetailedState.class, String.class, String.class);
                        setState.setAccessible(true);
                        setState.invoke(info, NetworkInfo.DetailedState.CONNECTED, null, null);
                        networkInfo = info;
                    } catch (Throwable t) {
                        Log.w(TAG, "Could not create a NetworkInfo", t);
                    }
                }
            }
            return networkInfo;
        }
    }

    private static NetworkCapabilities fakeCapabilities() {
        synchronized (LOCK) {
            if (!capabilitiesMade) {
                capabilitiesMade = true;
                int[] caps = {12 /* INTERNET */, 13 /* NOT_RESTRICTED */, 14 /* TRUSTED */,
                        15 /* NOT_VPN */, 16 /* VALIDATED */, 11 /* NOT_METERED */, 18 /* NOT_ROAMING */,
                        21 /* NOT_SUSPENDED */, 20 /* FOREGROUND */, 19 /* NOT_CONGESTED */};
                try {
                    if (Build.VERSION.SDK_INT >= 31) {
                        Class<?> builderClass = Class.forName("android.net.NetworkCapabilities$Builder");
                        Object builder = builderClass.getConstructor().newInstance();
                        builderClass.getMethod("addTransportType", int.class).invoke(builder, TRANSPORT_WIFI);
                        Method addCapability = builderClass.getMethod("addCapability", int.class);
                        for (int cap : caps) {
                            try {
                                addCapability.invoke(builder, cap);
                            } catch (Throwable ignored) {
                                // Some capabilities cannot be set by apps on some versions.
                            }
                        }
                        capabilities = (NetworkCapabilities) builderClass.getMethod("build").invoke(builder);
                    }
                } catch (Throwable t) {
                    Log.w(TAG, "NetworkCapabilities.Builder failed", t);
                }
                if (capabilities == null) {
                    try {
                        Constructor<NetworkCapabilities> constructor = NetworkCapabilities.class.getDeclaredConstructor();
                        constructor.setAccessible(true);
                        NetworkCapabilities nc = constructor.newInstance();
                        Method addTransport = NetworkCapabilities.class.getDeclaredMethod("addTransportType", int.class);
                        addTransport.setAccessible(true);
                        addTransport.invoke(nc, TRANSPORT_WIFI);
                        Method addCapability = NetworkCapabilities.class.getDeclaredMethod("addCapability", int.class);
                        addCapability.setAccessible(true);
                        for (int cap : caps) {
                            try {
                                addCapability.invoke(nc, cap);
                            } catch (Throwable ignored) {
                            }
                        }
                        capabilities = nc;
                    } catch (Throwable t) {
                        Log.w(TAG, "Could not create NetworkCapabilities", t);
                    }
                }
            }
            return capabilities;
        }
    }

    private static WifiInfo fakeWifiInfo() {
        synchronized (LOCK) {
            if (!wifiInfoMade) {
                wifiInfoMade = true;
                try {
                    if (Build.VERSION.SDK_INT >= 30) {
                        Class<?> builderClass = Class.forName("android.net.wifi.WifiInfo$Builder");
                        Object builder = builderClass.getConstructor().newInstance();
                        builderClass.getMethod("setSsid", byte[].class).invoke(builder, (Object) SSID.getBytes("UTF-8"));
                        builderClass.getMethod("setBssid", String.class).invoke(builder, BSSID);
                        builderClass.getMethod("setNetworkId", int.class).invoke(builder, 1);
                        builderClass.getMethod("setRssi", int.class).invoke(builder, -45);
                        wifiInfo = (WifiInfo) builderClass.getMethod("build").invoke(builder);
                    }
                } catch (Throwable t) {
                    Log.w(TAG, "WifiInfo.Builder failed", t);
                }
                if (wifiInfo == null) {
                    try {
                        Constructor<WifiInfo> constructor = WifiInfo.class.getDeclaredConstructor();
                        constructor.setAccessible(true);
                        wifiInfo = constructor.newInstance();
                    } catch (Throwable t) {
                        // Every WifiInfo getter is redirected here too, so null only matters to apps
                        // that null-check getConnectionInfo() itself.
                        Log.w(TAG, "Could not create a WifiInfo", t);
                    }
                }
            }
            return wifiInfo;
        }
    }

    private static void deliver(Object callback, Handler handler) {
        if (!(callback instanceof ConnectivityManager.NetworkCallback)) return;
        final ConnectivityManager.NetworkCallback networkCallback = (ConnectivityManager.NetworkCallback) callback;
        synchronized (CALLBACKS) {
            CALLBACKS.add(callback);
        }
        final Network net = fakeNetwork();
        if (net == null) return;
        Handler target = handler != null ? handler : new Handler(Looper.getMainLooper());
        target.post(new Runnable() {
            @Override
            public void run() {
                synchronized (CALLBACKS) {
                    if (!CALLBACKS.contains(networkCallback)) return;
                }
                try {
                    networkCallback.onAvailable(net);
                    NetworkCapabilities nc = fakeCapabilities();
                    if (nc != null) networkCallback.onCapabilitiesChanged(net, nc);
                } catch (Throwable t) {
                    Log.w(TAG, "Network callback threw", t);
                }
            }
        });
    }

    private static void forget(Object callback) {
        synchronized (CALLBACKS) {
            CALLBACKS.remove(callback);
        }
    }

    // endregion

    // region ConnectivityManager

    public static NetworkInfo getActiveNetworkInfo(ConnectivityManager cm) {
        return fakeNetworkInfo();
    }

    public static NetworkInfo getNetworkInfo(ConnectivityManager cm, int type) {
        return fakeNetworkInfo();
    }

    public static NetworkInfo getNetworkInfo(ConnectivityManager cm, Network network) {
        return fakeNetworkInfo();
    }

    public static NetworkInfo[] getAllNetworkInfo(ConnectivityManager cm) {
        NetworkInfo info = fakeNetworkInfo();
        return info == null ? new NetworkInfo[0] : new NetworkInfo[]{info};
    }

    public static Network getActiveNetwork(ConnectivityManager cm) {
        return fakeNetwork();
    }

    public static Network[] getAllNetworks(ConnectivityManager cm) {
        Network net = fakeNetwork();
        return net == null ? new Network[0] : new Network[]{net};
    }

    public static NetworkCapabilities getNetworkCapabilities(ConnectivityManager cm, Network network) {
        return fakeCapabilities();
    }

    public static LinkProperties getLinkProperties(ConnectivityManager cm, Network network) {
        return null;
    }

    public static boolean isActiveNetworkMetered(ConnectivityManager cm) {
        return false;
    }

    public static int getRestrictBackgroundStatus(ConnectivityManager cm) {
        return 1; // RESTRICT_BACKGROUND_STATUS_DISABLED
    }

    public static boolean getBackgroundDataSetting(ConnectivityManager cm) {
        return true;
    }

    public static boolean isDefaultNetworkActive(ConnectivityManager cm) {
        return true;
    }

    public static boolean bindProcessToNetwork(ConnectivityManager cm, Network network) {
        return true;
    }

    public static void registerDefaultNetworkCallback(ConnectivityManager cm, ConnectivityManager.NetworkCallback callback) {
        deliver(callback, null);
    }

    public static void registerDefaultNetworkCallback(ConnectivityManager cm, ConnectivityManager.NetworkCallback callback, Handler handler) {
        deliver(callback, handler);
    }

    public static void registerNetworkCallback(ConnectivityManager cm, NetworkRequest request, ConnectivityManager.NetworkCallback callback) {
        deliver(callback, null);
    }

    public static void registerNetworkCallback(ConnectivityManager cm, NetworkRequest request, ConnectivityManager.NetworkCallback callback, Handler handler) {
        deliver(callback, handler);
    }

    public static void registerNetworkCallback(ConnectivityManager cm, NetworkRequest request, PendingIntent operation) {
    }

    public static void requestNetwork(ConnectivityManager cm, NetworkRequest request, ConnectivityManager.NetworkCallback callback) {
        deliver(callback, null);
    }

    public static void requestNetwork(ConnectivityManager cm, NetworkRequest request, ConnectivityManager.NetworkCallback callback, Handler handler) {
        deliver(callback, handler);
    }

    public static void requestNetwork(ConnectivityManager cm, NetworkRequest request, ConnectivityManager.NetworkCallback callback, int timeoutMs) {
        deliver(callback, null);
    }

    public static void requestNetwork(ConnectivityManager cm, NetworkRequest request, ConnectivityManager.NetworkCallback callback, Handler handler, int timeoutMs) {
        deliver(callback, handler);
    }

    public static void requestNetwork(ConnectivityManager cm, NetworkRequest request, PendingIntent operation) {
    }

    public static void unregisterNetworkCallback(ConnectivityManager cm, ConnectivityManager.NetworkCallback callback) {
        forget(callback);
    }

    public static void unregisterNetworkCallback(ConnectivityManager cm, PendingIntent operation) {
    }

    // endregion

    // region NetworkInfo

    public static boolean isConnected(NetworkInfo info) {
        return true;
    }

    public static boolean isConnectedOrConnecting(NetworkInfo info) {
        return true;
    }

    public static boolean isAvailable(NetworkInfo info) {
        return true;
    }

    public static boolean isRoaming(NetworkInfo info) {
        return false;
    }

    public static boolean isFailover(NetworkInfo info) {
        return false;
    }

    public static int getType(NetworkInfo info) {
        return TYPE_WIFI;
    }

    public static String getTypeName(NetworkInfo info) {
        return "WIFI";
    }

    public static int getSubtype(NetworkInfo info) {
        return 0;
    }

    public static String getSubtypeName(NetworkInfo info) {
        return "";
    }

    public static NetworkInfo.State getState(NetworkInfo info) {
        return NetworkInfo.State.CONNECTED;
    }

    public static NetworkInfo.DetailedState getDetailedState(NetworkInfo info) {
        return NetworkInfo.DetailedState.CONNECTED;
    }

    public static String getExtraInfo(NetworkInfo info) {
        return "\"" + SSID + "\"";
    }

    // endregion

    // region NetworkCapabilities

    public static boolean hasCapability(NetworkCapabilities nc, int capability) {
        return capability != NET_CAPABILITY_CAPTIVE_PORTAL;
    }

    public static boolean hasTransport(NetworkCapabilities nc, int transport) {
        return transport == TRANSPORT_WIFI;
    }

    public static int getLinkDownstreamBandwidthKbps(NetworkCapabilities nc) {
        return 200_000;
    }

    public static int getLinkUpstreamBandwidthKbps(NetworkCapabilities nc) {
        return 100_000;
    }

    public static int getSignalStrength(NetworkCapabilities nc) {
        return -45;
    }

    // endregion

    // region WifiManager / WifiInfo

    public static boolean isWifiEnabled(WifiManager wm) {
        return true;
    }

    public static int getWifiState(WifiManager wm) {
        return WifiManager.WIFI_STATE_ENABLED;
    }

    public static WifiInfo getConnectionInfo(WifiManager wm) {
        return fakeWifiInfo();
    }

    public static DhcpInfo getDhcpInfo(WifiManager wm) {
        DhcpInfo dhcp = new DhcpInfo();
        dhcp.ipAddress = IP_ADDRESS;
        dhcp.gateway = GATEWAY;
        dhcp.dns1 = GATEWAY;
        dhcp.netmask = 0x00ffffff;
        dhcp.serverAddress = GATEWAY;
        dhcp.leaseDuration = 86400;
        return dhcp;
    }

    public static List<?> getScanResults(WifiManager wm) {
        return new ArrayList<>();
    }

    public static List<?> getConfiguredNetworks(WifiManager wm) {
        return new ArrayList<>();
    }

    public static boolean startScan(WifiManager wm) {
        return true;
    }

    public static boolean isScanAlwaysAvailable(WifiManager wm) {
        return true;
    }

    public static String getSSID(WifiInfo info) {
        return "\"" + SSID + "\"";
    }

    public static String getBSSID(WifiInfo info) {
        return BSSID;
    }

    public static int getRssi(WifiInfo info) {
        return -45;
    }

    public static int getLinkSpeed(WifiInfo info) {
        return 433;
    }

    public static int getFrequency(WifiInfo info) {
        return 5180;
    }

    public static int getNetworkId(WifiInfo info) {
        return 1;
    }

    public static int getIpAddress(WifiInfo info) {
        return IP_ADDRESS;
    }

    public static String getMacAddress(WifiInfo info) {
        return "02:00:00:00:00:00";
    }

    public static SupplicantState getSupplicantState(WifiInfo info) {
        return SupplicantState.COMPLETED;
    }

    public static boolean getHiddenSSID(WifiInfo info) {
        return false;
    }

    // endregion

    // region TelephonyManager / InetAddress

    public static int getDataState(TelephonyManager tm) {
        return TelephonyManager.DATA_CONNECTED;
    }

    public static boolean isDataEnabled(TelephonyManager tm) {
        return true;
    }

    public static boolean isReachable(InetAddress address, int timeout) {
        return true;
    }

    public static boolean isReachable(InetAddress address, NetworkInterface netif, int ttl, int timeout) {
        return true;
    }

    // endregion
}
