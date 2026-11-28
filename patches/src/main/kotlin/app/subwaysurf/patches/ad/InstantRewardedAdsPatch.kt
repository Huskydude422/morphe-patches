package app.subwaysurf.patches.ad

import app.morphe.patcher.patch.rawResourcePatch
import app.subwaysurf.patches.shared.Constants.COMPATIBILITY_SUBWAYSURF
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites

// Rewarded ads complete at once: AdsHandler.WatchAd, AdsButtonWidget.RequestOrPlay and SkipAdWithTicket call
// OnRewardedAdClosed(RewardedAdStatus.Success = 3) instead of playing a video; ad availability checks report
// ready (AdNativeStatus.Ready = 1) and ticket skipping is turned off.
private val SITES = linkedMapOf(
    "3.42.2" to listOf(
        NativeSite("AdsHandler.WatchAd", "f40300aa20ae4694603e40f9741200f9400d00b4740a01d0946a47f9810240f9", 16, "e00313aa61008052fa01009441000014"),
        NativeSite("AdsButtonWidget.RequestOrPlay", "fe57bea9f44f01a97420019088527d39", 0, "61008052f8010014"),
        NativeSite("AdsButtonWidget.HasToSkipAdDueToTickets", "fe0f1ef8f44f01a9542001f088767d39", 0, "00008052c0035fd6"),
        NativeSite("AdsButtonWidget.SkipAdWithTicket", "ff4302d1fe5707a9f44f08a9552001f0", 0, "6100805289feff17"),
        NativeSite("AdPlacementsManager.CanSkipAdWithTickets", "fe0f1ef8f44f01a9d41801b088226c39", 0, "00008052c0035fd6"),
        NativeSite("AdManager.IsInitializedFor", "fe0f1ef8f44f01a93f08007183000054", 0, "20008052c0035fd6"),
        NativeSite("AdManager.HasAdAvailable", "fe0f1ff808a04039e80000343f080071", 0, "20008052c0035fd6"),
        NativeSite("AdPlacementsManager.GetRVNativeStatus", "fe0f1ef8f44f01a9d31801b07401019068366c39", 0, "20008052c0035fd6"),
        NativeSite("AdPlacementsManager.AreAdsCompletelyOffline", "fe0f1ef8f44f01a9d41801b088326c39", 0, "00008052c0035fd6"),
    ),
    "3.72.0" to listOf(
        NativeSite("AdsHandler.WatchAd", "f40300aa30f32994603e40f9741200f9400d00b414400190944244f9810240f9", 16, "e00313aa610080520902009441000014"),
        NativeSite("AdsButtonWidget.RequestOrPlay", "fe57bea9f44f01a9745b01d0881e4539", 0, "61008052f8010014"),
        NativeSite("AdsButtonWidget.HasToSkipAdDueToTickets", "fe0f1ef8f44f01a9745b01b088424539", 0, "00008052c0035fd6"),
        NativeSite("AdsButtonWidget.SkipAdWithTicket", "ff4302d1fe5707a9f44f08a9755b01b0", 0, "6100805289feff17"),
        NativeSite("AdPlacementsManager.CanSkipAdWithTickets", "fe0f1df8f65701a9f44f02a9155201f0", 0, "00008052c0035fd6"),
        NativeSite("AdPlacementsManager.CanSkipAdWithTickets", "fe57bea9f44f01a9155201f0a80e7e39", 0, "00008052c0035fd6"),
        NativeSite("AdManager.IsInitializedFor", "fe0f1ef8f44f01a93f08007183000054", 0, "20008052c0035fd6"),
        NativeSite("AdManager.HasAdAvailable", "fe0f1ff808e04039e80000343f080071", 0, "20008052c0035fd6"),
        NativeSite("AdPlacementsManager.GetRVNativeStatus", "fe0f1ef8f44f01a9145201f0333401b0881e7e39", 0, "20008052c0035fd6"),
        NativeSite("AdPlacementsManager.AreAdsCompletelyOffline", "fe0f1ef8f44f01a9145201f0881a7e39", 0, "00008052c0035fd6"),
    ),
)

@Suppress("unused")
val subwaySurfersInstantRewardedAds = rawResourcePatch(
    name = "Subway Surfers Instant Rewarded Ads",
    description = "Rewarded ad buttons grant their reward immediately without playing a video, and ad availability is forced ready so shop ad offers work without the ad SDK. Interstitial and banner ads are untouched.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF)

    execute {
        applyNativeSites(get("lib/arm64-v8a/libil2cpp.so", true), SITES)
    }
}
