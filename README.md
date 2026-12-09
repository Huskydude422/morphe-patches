# 🧩 Fork of legendsciber's Patches

Morphe Patches repository by legendsciber.

## ❓ About

This is a collection of [Morphe](https://github.com/MorpheApp) patches maintained by legendsciber.

## 🩹 Patches list

<!-- PATCHES_START EXPANDED -->
> **[v1.15.0](https://github.com/Huskydude422/morphe-patches/releases/tag/v1.15.0)**&nbsp;&nbsp;•&nbsp;&nbsp;`main`&nbsp;&nbsp;•&nbsp;&nbsp;61 patches total
<details open>
<summary>📦 System UI Plug-in (AOSP mod)&nbsp;&nbsp;•&nbsp;&nbsp;1 patch</summary>
<br>

**🎯 Supported versions:**

| 1.0 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [AOSP SystemUI plug-in blocker](#aosp-systemui-plug-in-blocker) | Turns the old "System UI Plug-in" into a clean blocker: pick which HyperOS SystemUI plug-ins to block so SystemUI falls back to AOSP (volume panel and power menu by default). Focus notifications are no longer blocked, which fixes HyperIsland. | • AOSP volume panel<br>• AOSP power menu<br>• Block the control center plug-in (experimental)<br>• Block Xiaomi's extra quick settings tiles<br>• Block MiPlay media output<br>• Block focus notifications (breaks HyperIsland)<br>• Block the unimportant-notification filter<br>• Block notification statistics<br>• Install as a normal app |

</details>

<details open>
<summary>📦 Attack Hole&nbsp;&nbsp;•&nbsp;&nbsp;6 patches</summary>
<br>

**🎯 Supported versions:**

| 1.0.20 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [Attack Hole Free IAP](#attack-hole-free-iap) | Shop purchases (gem and coin packs, starter packs, No Ads, VIP) are granted instantly and free without Google Play billing, also when offline. |  |
| [Attack Hole Instant Rewarded Ads](#attack-hole-instant-rewarded-ads) | Rewarded ad buttons (extra coins, skins, revives, upgrades) grant their reward immediately without playing a video, and they are always available. |  |
| [Attack Hole Remove Ads](#attack-hole-remove-ads) | Removes interstitial and banner ads and counts No Ads as bought. Depends on Instant Rewarded Ads, so rewarded videos are skipped while their rewards are still granted. |  |
| [Attack Hole Unlock All Items](#attack-hole-unlock-all-items) | Owns every hole skin and weapon skin, on new and existing saves. Meant for this offline build. |  |
| [Attack Hole VIP](#attack-hole-vip) | Makes the VIP subscription always active, with its VIP-only skins and perks. |  |
| [Offline network](#offline-network) | Removes every network permission (the app can no longer reach the internet) and makes the app always believe it is connected to Wi-Fi, whichever way it checks: Android's connectivity and Wi-Fi APIs (network type, capabilities, callbacks, Wi-Fi name / signal / IP), Unity's internet reachability, and the games' own server pings. Online-only content (downloads, events, cloud save, ads) still cannot load. For the Subway Surfers games, "Online when available" (on by default) keeps the internet so CDN downloads still work while online, and only makes the game always think it is online so it keeps playing when the device is offline. | • Keep network-state permissions<br>• Online when available (Subway Surfers) |

</details>

<details open>
<summary>📦 MGC (Google Camera port)&nbsp;&nbsp;•&nbsp;&nbsp;3 patches</summary>
<br>

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [Block BSG promo and ads](#block-bsg-promo-and-ads) | Removes the BSG first-run popup ("Turned on by default" / Telegram advert) and the WebView ads it enables. |  |
| [Bypass signature verification](#bypass-signature-verification) | Stops the Pairip signature check from closing the app after it is re-signed. Required for any patched MGC build to launch. |  |
| [Change package name](#change-package-name) | Changes MGC's package name (default com.xiaomi.factory.mmi) so it installs as a separate app. | • Package name |

</details>

<details open>
<summary>📦 Brave Browser&nbsp;&nbsp;•&nbsp;&nbsp;7 patches</summary>
<br>

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [Brave AMOLED theme](#brave-amoled-theme) | Patch-time AMOLED dark theme (issue #21): rewrites Brave dark chrome surfaces to pure black (or a custom opaque hex). Raised surfaces — buttons, cards, sheets and the Material You container ladder — can take their own surface color instead of one flat black, so the UI keeps an elevation step like Material 3. Optional text and accent colors (defaults keep Brave's #f0f2ff / #737ade). Forces Material You dynamic colors off in bytecode (the pref is non-persistent) and overrides system neutral night roles on Android 12+; leaving that force off keeps the Material You roles and low-lStar selectors untouched. Apply Dark theme in Brave to see it. Does not change web content force-dark, NTP theme collections, or add a runtime color picker. Default off. | • AMOLED background<br>• Text color<br>• Accent color<br>• Disable Material You dynamic colors<br>• Surfaces use the background color<br>• Surface / button color |
| [Brave Chrome-like look](#brave-chrome-like-look) | Makes Brave look like stock Chrome: moves Brave's purple-tinted palette onto Chromium's grays and Google blue, turns Material You dynamic colors on by default (Android 12+), keeps the toolbar at the top by default and hides the Brave Rewards button. Every default can still be changed in Brave's settings afterwards. Don't combine with Brave AMOLED theme. | • Chromium colors<br>• Recolor icons too<br>• Material You by default<br>• Top toolbar by default<br>• Hide the Brave Rewards button |
| [Brave NTP four-column tiles](#brave-ntp-four-column-tiles) | Experimental version-unpinned patch (issue #24): keeps the new-tab pinned and most-visited tiles in a four-column grid that extends downwards, the same layout Brave uses with no background image, and keeps that layout when a background image is enabled. Neutralizes the "brave.new_tab_page.show_background_image" gate in the NTP builder that otherwise forces the tiles into a single horizontally scrolling row. Default off. |  |
| [Brave Origin](#brave-origin) | Unlocks Brave Origin and enables feature toggle controls. |  |
| [Brave Startup Performance Optimization](#brave-startup-performance-optimization) | Optimizes startup time and eliminates background CPU/disk overhead by disabling unused OEM carrier partner customizations. Marks PartnerBrowserCustomizations initialized without SharedPreferences/ContentResolver/ThreadPool/timeout work, drains init callbacks immediately, and forces partner homepage and incognito lockdown gates closed. |  |
| [Custom NTP wallpaper](#custom-ntp-wallpaper) | Alpha experimental version-unpinned patch (issue #13): forces the Brave new-tab background to a custom PNG chosen at patch time. Rewrites the Java ambient wallpaper catalog (BackgroundImage drawable resource id) and makes wallpaper callbacks use it instead of native branded/URL images. IMPORTANT: crop the image to your current screen resolution first, then select that file in the patch options. Brave's New tab page settings only toggle "Show background images". Default off. | • Custom NTP wallpaper |
| [Shields in menu](#shields-in-menu) | Hides the Brave Shields button in the address bar and replaces the "Make Brave default" app-menu entry with a "Brave Shields" entry that opens Shields. |  |

</details>

<details open>
<summary>📦 Brave Beta&nbsp;&nbsp;•&nbsp;&nbsp;7 patches</summary>
<br>

**🎯 Supported versions:**

| 1.102.61 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [Brave AMOLED theme](#brave-amoled-theme) | Patch-time AMOLED dark theme (issue #21): rewrites Brave dark chrome surfaces to pure black (or a custom opaque hex). Raised surfaces — buttons, cards, sheets and the Material You container ladder — can take their own surface color instead of one flat black, so the UI keeps an elevation step like Material 3. Optional text and accent colors (defaults keep Brave's #f0f2ff / #737ade). Forces Material You dynamic colors off in bytecode (the pref is non-persistent) and overrides system neutral night roles on Android 12+; leaving that force off keeps the Material You roles and low-lStar selectors untouched. Apply Dark theme in Brave to see it. Does not change web content force-dark, NTP theme collections, or add a runtime color picker. Default off. | • AMOLED background<br>• Text color<br>• Accent color<br>• Disable Material You dynamic colors<br>• Surfaces use the background color<br>• Surface / button color |
| [Brave Chrome-like look](#brave-chrome-like-look) | Makes Brave look like stock Chrome: moves Brave's purple-tinted palette onto Chromium's grays and Google blue, turns Material You dynamic colors on by default (Android 12+), keeps the toolbar at the top by default and hides the Brave Rewards button. Every default can still be changed in Brave's settings afterwards. Don't combine with Brave AMOLED theme. | • Chromium colors<br>• Recolor icons too<br>• Material You by default<br>• Top toolbar by default<br>• Hide the Brave Rewards button |
| [Brave NTP four-column tiles](#brave-ntp-four-column-tiles) | Experimental version-unpinned patch (issue #24): keeps the new-tab pinned and most-visited tiles in a four-column grid that extends downwards, the same layout Brave uses with no background image, and keeps that layout when a background image is enabled. Neutralizes the "brave.new_tab_page.show_background_image" gate in the NTP builder that otherwise forces the tiles into a single horizontally scrolling row. Default off. |  |
| [Brave Origin](#brave-origin) | Unlocks Brave Origin and enables feature toggle controls. |  |
| [Brave Startup Performance Optimization](#brave-startup-performance-optimization) | Optimizes startup time and eliminates background CPU/disk overhead by disabling unused OEM carrier partner customizations. Marks PartnerBrowserCustomizations initialized without SharedPreferences/ContentResolver/ThreadPool/timeout work, drains init callbacks immediately, and forces partner homepage and incognito lockdown gates closed. |  |
| [Custom NTP wallpaper](#custom-ntp-wallpaper) | Alpha experimental version-unpinned patch (issue #13): forces the Brave new-tab background to a custom PNG chosen at patch time. Rewrites the Java ambient wallpaper catalog (BackgroundImage drawable resource id) and makes wallpaper callbacks use it instead of native branded/URL images. IMPORTANT: crop the image to your current screen resolution first, then select that file in the patch options. Brave's New tab page settings only toggle "Show background images". Default off. | • Custom NTP wallpaper |
| [Shields in menu](#shields-in-menu) | Hides the Brave Shields button in the address bar and replaces the "Make Brave default" app-menu entry with a "Brave Shields" entry that opens Shields. |  |

</details>

<details open>
<summary>📦 Brave Nightly&nbsp;&nbsp;•&nbsp;&nbsp;7 patches</summary>
<br>

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [Brave AMOLED theme](#brave-amoled-theme) | Patch-time AMOLED dark theme (issue #21): rewrites Brave dark chrome surfaces to pure black (or a custom opaque hex). Raised surfaces — buttons, cards, sheets and the Material You container ladder — can take their own surface color instead of one flat black, so the UI keeps an elevation step like Material 3. Optional text and accent colors (defaults keep Brave's #f0f2ff / #737ade). Forces Material You dynamic colors off in bytecode (the pref is non-persistent) and overrides system neutral night roles on Android 12+; leaving that force off keeps the Material You roles and low-lStar selectors untouched. Apply Dark theme in Brave to see it. Does not change web content force-dark, NTP theme collections, or add a runtime color picker. Default off. | • AMOLED background<br>• Text color<br>• Accent color<br>• Disable Material You dynamic colors<br>• Surfaces use the background color<br>• Surface / button color |
| [Brave Chrome-like look](#brave-chrome-like-look) | Makes Brave look like stock Chrome: moves Brave's purple-tinted palette onto Chromium's grays and Google blue, turns Material You dynamic colors on by default (Android 12+), keeps the toolbar at the top by default and hides the Brave Rewards button. Every default can still be changed in Brave's settings afterwards. Don't combine with Brave AMOLED theme. | • Chromium colors<br>• Recolor icons too<br>• Material You by default<br>• Top toolbar by default<br>• Hide the Brave Rewards button |
| [Brave NTP four-column tiles](#brave-ntp-four-column-tiles) | Experimental version-unpinned patch (issue #24): keeps the new-tab pinned and most-visited tiles in a four-column grid that extends downwards, the same layout Brave uses with no background image, and keeps that layout when a background image is enabled. Neutralizes the "brave.new_tab_page.show_background_image" gate in the NTP builder that otherwise forces the tiles into a single horizontally scrolling row. Default off. |  |
| [Brave Origin](#brave-origin) | Unlocks Brave Origin and enables feature toggle controls. |  |
| [Brave Startup Performance Optimization](#brave-startup-performance-optimization) | Optimizes startup time and eliminates background CPU/disk overhead by disabling unused OEM carrier partner customizations. Marks PartnerBrowserCustomizations initialized without SharedPreferences/ContentResolver/ThreadPool/timeout work, drains init callbacks immediately, and forces partner homepage and incognito lockdown gates closed. |  |
| [Custom NTP wallpaper](#custom-ntp-wallpaper) | Alpha experimental version-unpinned patch (issue #13): forces the Brave new-tab background to a custom PNG chosen at patch time. Rewrites the Java ambient wallpaper catalog (BackgroundImage drawable resource id) and makes wallpaper callbacks use it instead of native branded/URL images. IMPORTANT: crop the image to your current screen resolution first, then select that file in the patch options. Brave's New tab page settings only toggle "Show background images". Default off. | • Custom NTP wallpaper |
| [Shields in menu](#shields-in-menu) | Hides the Brave Shields button in the address bar and replaces the "Make Brave default" app-menu entry with a "Brave Shields" entry that opens Shields. |  |

</details>

<details open>
<summary>📦 ContentCam&nbsp;&nbsp;•&nbsp;&nbsp;4 patches</summary>
<br>

**🎯 Supported versions:**

| 2.9.0 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [Change package name](#change-package-name) | Changes ContentCam's package name (default com.xiaomi.runin) so it installs as a separate app. | • Package name |
| [Disable license check](#disable-license-check) | Stops the Google Play license check that closes the app when it isn't installed from Play. |  |
| [Remove rate prompt](#remove-rate-prompt) | The app never asks you to rate it. |  |
| [Unlock premium](#unlock-premium) | Unlocks ContentCam Premium. |  |

</details>

<details open>
<summary>📦 Subway Surfers&nbsp;&nbsp;•&nbsp;&nbsp;13 patches</summary>
<br>

**🎯 Supported versions:**

| 3.42.2 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [Offline network](#offline-network) | Removes every network permission (the app can no longer reach the internet) and makes the app always believe it is connected to Wi-Fi, whichever way it checks: Android's connectivity and Wi-Fi APIs (network type, capabilities, callbacks, Wi-Fi name / signal / IP), Unity's internet reachability, and the games' own server pings. Online-only content (downloads, events, cloud save, ads) still cannot load. For the Subway Surfers games, "Online when available" (on by default) keeps the internet so CDN downloads still work while online, and only makes the game always think it is online so it keeps playing when the device is offline. | • Keep network-state permissions<br>• Online when available (Subway Surfers) |
| [Subway Surfers Backport Boards and Profile Items](#subway-surfers-backport-boards-and-profile-items) | Adds hoverboards (with their upgrades), profile portraits and profile frames from a newer version of Subway Surfers: their gamedata and shop products, their Addressables entries and the bundles shipped inside the newer APK. Needs the newer APK as the donor. | • Donor APK<br>• Boards<br>• Profile portraits and frames<br>• Also add new board upgrades<br>• Show in the board screen<br>• Downloaded bundles folder<br>• Use the donor's text |
| [Subway Surfers Backport Characters](#subway-surfers-backport-characters) | Adds characters from a newer version of Subway Surfers: their gamedata and shop products, their Addressables entries and the bundles shipped inside the newer APK. Needs the newer APK as the donor. | • Donor APK<br>• Characters<br>• Downloaded bundles folder<br>• Use the donor's text<br>• Show in the character screen<br>• Also add new outfits (experimental) |
| [Subway Surfers Backport Music](#subway-surfers-backport-music) | Adds the boombox songs of a newer version of Subway Surfers to the boombox in Settings: their Addressables entries and any song bundles shipped inside the newer APK. Needs the newer APK as the donor. | • Donor APK<br>• Downloaded bundles folder<br>• Use the donor's text |
| [Subway Surfers Backport Stages](#subway-surfers-backport-stages) | Adds the stages (world tour cities) of a newer version of Subway Surfers: their gamedata, their Addressables entries and the theme bundles shipped inside the newer APK, with each stage's own song. Pick a stage with Stage Selector. Needs the newer APK as the donor. | • Donor APK<br>• Stages<br>• Prefer the donor's built-in stages<br>• Downloaded bundles folder<br>• Use the donor's text |
| [Subway Surfers Built-in Gamedata Only](#subway-surfers-built-in-gamedata-only) | Stops the game from downloading gamedata (characters, products, events) from SYBO's servers, so the gamedata inside the APK, including anything other patches changed, is what the game uses. Character and board bundles still download from SYBO's CDN as usual. |  |
| [Subway Surfers Free IAP](#subway-surfers-free-iap) | Coins, keys and shop items are granted instantly and free without Google Play billing. |  |
| [Subway Surfers Instant Rewarded Ads](#subway-surfers-instant-rewarded-ads) | Rewarded ad buttons grant their reward immediately without playing a video, and ad availability is forced ready so shop ad offers work without the ad SDK. Interstitial and banner ads are untouched. |  |
| [Subway Surfers Playable Officer](#subway-surfers-playable-officer) | Experimental. Adds the officer (the guard who chases you) as a surfer. In runs he takes the place of a stand-in surfer's model, uses the guard look of the stage (or the one picked with the guard picker) and plays his own chase animations when you jump, roll and change lanes, while another officer still chases you. The character screen shows the stand-in. | • Stand-in surfer |
| [Subway Surfers Remove Ads](#subway-surfers-remove-ads) | Removes interstitial and banner ads. Depends on Instant Rewarded Ads, so rewarded videos are skipped while their rewards are still granted. |  |
| [Subway Surfers Remove Rate Prompt](#subway-surfers-remove-rate-prompt) | The game never asks you to rate it. |  |
| [Subway Surfers Stage Selector](#subway-surfers-stage-selector) | Turns the Country row in Settings into a stage picker: it opens a list of every stage (city) the game can load, including backported ones, and the chosen stage loads right away and stays selected after a restart. The main menu's free Token Box button becomes a guard picker: the guard (and dog) of the chosen stage chases you on every stage. Stages that are not built into the APK download from SYBO's CDN when first picked. | • Only built-in stages |
| [Subway Surfers Unlock All Items](#subway-surfers-unlock-all-items) | Owns every character, outfit, hoverboard, board upgrade, profile portrait and frame, including backported ones, on new and existing saves. Meant for this offline build. |  |

</details>

<details open>
<summary>📦 Subway Surfers City&nbsp;&nbsp;•&nbsp;&nbsp;8 patches</summary>
<br>

**🎯 Supported versions:**

| 2.2.1 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [Offline network](#offline-network) | Removes every network permission (the app can no longer reach the internet) and makes the app always believe it is connected to Wi-Fi, whichever way it checks: Android's connectivity and Wi-Fi APIs (network type, capabilities, callbacks, Wi-Fi name / signal / IP), Unity's internet reachability, and the games' own server pings. Online-only content (downloads, events, cloud save, ads) still cannot load. For the Subway Surfers games, "Online when available" (on by default) keeps the internet so CDN downloads still work while online, and only makes the game always think it is online so it keeps playing when the device is offline. | • Keep network-state permissions<br>• Online when available (Subway Surfers) |
| [Subway Surfers City Backport Skins](#subway-surfers-city-backport-skins) | Adds surfer skins from a newer Subway Surfers City (2.5.0, the last version on the same Unity version): their configs, gamedata and Addressables entries. The skins' models download from SYBO's CDN like the game's own remote skins. Use with Unlock All to own them. Needs the newer APK as the donor. | • Donor APK<br>• Skins<br>• Also skins that need a surfer's newer main bundle (experimental)<br>• Use the donor's text<br>• Downloaded bundles folder |
| [Subway Surfers City Free IAP](#subway-surfers-city-free-iap) | Real-money shop items are granted instantly and free without Google Play billing. |  |
| [Subway Surfers City Instant Rewarded Ads](#subway-surfers-city-instant-rewarded-ads) | Rewarded ad buttons grant their reward immediately without playing a video or needing a connection. Interstitial ads are untouched. |  |
| [Subway Surfers City Offline](#subway-surfers-city-offline) | Stops the game from checking for updates and from talking to SYBO's game servers: no "update required" prompt, the gamedata inside the APK is always used (including anything other patches changed), and login, cloud save and analytics are switched off. Downloadable content still comes from SYBO's CDN while online, and the game plays offline once it has it. | • Block the game server |
| [Subway Surfers City Remove Ads](#subway-surfers-city-remove-ads) | Removes interstitial ads and never starts the ad SDK. Depends on Instant Rewarded Ads, so rewarded videos are skipped while their rewards are still granted. |  |
| [Subway Surfers City Remove Rate Prompt](#subway-surfers-city-remove-rate-prompt) | The game never asks you to rate it. |  |
| [Subway Surfers City Unlock All](#subway-surfers-city-unlock-all) | Owns every surfer, surfer skin and board, on new and existing saves. Meant for this offline build. | • Include unreleased surfers |

</details>

<details open>
<summary>📦 Video to Wallpaper&nbsp;&nbsp;•&nbsp;&nbsp;3 patches</summary>
<br>

**🎯 Supported versions:**

| 1.1.15 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [Offline network](#offline-network) | Removes every network permission (the app can no longer reach the internet) and makes the app always believe it is connected to Wi-Fi, whichever way it checks: Android's connectivity and Wi-Fi APIs (network type, capabilities, callbacks, Wi-Fi name / signal / IP), Unity's internet reachability, and the games' own server pings. Online-only content (downloads, events, cloud save, ads) still cannot load. For the Subway Surfers games, "Online when available" (on by default) keeps the internet so CDN downloads still work while online, and only makes the game always think it is online so it keeps playing when the device is offline. | • Keep network-state permissions<br>• Online when available (Subway Surfers) |
| [Remove rate prompt](#remove-rate-prompt) | The app never asks you to rate it. |  |
| [Unlock premium](#unlock-premium) | Unlocks the premium purchase: add as many video wallpapers as you like. |  |

</details>

<details open>
<summary>📦 Lively Wallpapers&nbsp;&nbsp;•&nbsp;&nbsp;2 patches</summary>
<br>

**🎯 Supported versions:**

| 5.9 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [Remove ads](#remove-ads) | Stops AdMob from starting and never loads or shows the app-open and interstitial ads. |  |
| [Unlock VIP](#unlock-vip) | Unlocks Forever VIP: every VIP wallpaper and setting, no "Unpaid version" bar. Purchases, restore and exchange codes are not needed. |  |

</details>

<!-- PATCHES_END -->

#### How to use these patches

Click here to add these patches to Morphe: https://morphe.software/add-source?github=legendsciber/morphe-patches

Or manually add this repository url as a patch source in Morphe: https://github.com/legendsciber/morphe-patches

### 🛠️ Building

To build legendsciber's Morphe Patches,
you can follow the [Morphe documentation](https://github.com/MorpheApp/morphe-documentation).

## 📜 License

Fork of legendsciber's Patches is licensed under the [GNU General Public License v3.0](LICENSE)
