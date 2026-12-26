# 🧩 Morphe Patches

Morphe Patches repository by Huskydude422.

## ❓ About

This is a collection of [Morphe](https://github.com/MorpheApp) patches maintained by Huskydude422.

## 🩹 Patches list

<!-- PATCHES_START EXPANDED -->
> **[v1.19.0](https://github.com/Huskydude422/morphe-patches/releases/tag/v1.19.0)**&nbsp;&nbsp;•&nbsp;&nbsp;`main`&nbsp;&nbsp;•&nbsp;&nbsp;115 patches total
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
<summary>📦 ContentCam&nbsp;&nbsp;•&nbsp;&nbsp;5 patches</summary>
<br>

**🎯 Supported versions:**

| 2.9.0 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [Bypass camera limits](#bypass-camera-limits) | Unlocks 60fps, 50fps, 4K and 4K60 when the phone hides them from third-party apps (e.g. Xiaomi/HyperOS) and requests those frame rates directly. Use with a whitelisted package name; if the camera then misbehaves, the phone really doesn't allow it. |  |
| [Change package name](#change-package-name) | Changes ContentCam's package name (default com.xiaomi.runin) so it installs as a separate app. | • Package name |
| [Disable license check](#disable-license-check) | Stops the Google Play license check that closes the app when it isn't installed from Play. |  |
| [Remove rate prompt](#remove-rate-prompt) | The app never asks you to rate it. |  |
| [Unlock premium](#unlock-premium) | Unlocks ContentCam Premium. |  |

</details>

<details open>
<summary>📦 Pinterest&nbsp;&nbsp;•&nbsp;&nbsp;43 patches</summary>
<br>

**🎯 Supported versions:**

| 14.39.0 | 14.43.0 | 14.44.0 | 14.45.0 | 14.46.0 | 14.47.0 |
| :---: | :---: | :---: | :---: | :---: | :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [Choose startup tab](#choose-startup-tab) | Choose Home, Search or Saved for fresh launcher starts. Keeps deep links, notifications and restored sessions unchanged. Configure in Morphe settings. |  |
| [Copy direct link](#copy-direct-link) | Adds a "Copy direct link" option to the pin menu, copying the direct CDN media link instead of the Pinterest web link. |  |
| [Disable AppsFlyer tracking](#disable-appsflyer-tracking) | Neutralises the AppsFlyer attribution SDK, so no install, event or uninstall data leaves the device. |  |
| [Disable Google Engage](#disable-google-engage) | Stops Pinterest publishing your content to Google (Discover, Assistant, Play Store). |  |
| [Disable Google Engage worker](#disable-google-engage-worker) | Blocks the periodic Google Engage job, the other way content reaches Google. |  |
| [Disable ads](#disable-ads) | Removes sponsored pins from the home, search, related and board feeds. Also carries the "Hide product pins" and "Hide board modules in search" filters, the default-on "Hide sponsored search terms" filter, and the opt-in "Hide video pins" filter and the default-on "Hide AI-labeled Pins" filter, all switchable from the Morphe settings screen. |  |
| [Disable email confirmation dialog](#disable-email-confirmation-dialog) | Closes the "confirm your email" modal, and similar ones, when enabled in Morphe settings. |  |
| [Disable in-app share sheet](#disable-in-app-share-sheet) | Closes Pinterest's in-app share sheet as soon as it appears (for example the one that opens after you download an image), when the matching Morphe setting is enabled. |  |
| [Disable save sounds](#disable-save-sounds) | Silences the sound effects Pinterest plays when you save a Pin to a board or perform a similar action, when the matching Morphe setting is enabled. |  |
| [Disable third-party trackers](#disable-third-party-trackers) | Turns off the embedded advertising and telemetry SDKs (AdMob, Bugsnag, Firebase, Privacy Sandbox) and strips the Advertising ID permission. This patch leaves Firebase Messaging enabled. |  |
| [Download board](#download-board) | Adds an option to the board's "…" menu to bulk download the images and videos of the loaded pins. |  |
| [Download images in highest available quality](#download-images-in-highest-available-quality) | Checks for an original image before downloading, with automatic fallback to the largest available app variant. |  |
| [Download pin from long press](#download-pin-from-long-press) | Adds a download action to the long-press pin menu, including the list layout on Pinterest 14.45.0. |  |
| [Download video](#download-video) | Adds a "Download video" option to the pin menu, saving the clip to the Downloads folder. |  |
| [Filter pin menu actions](#filter-pin-menu-actions) | Hides selected native pin menu actions by their localized labels, one per line. |  |
| [GmsCore support for Pinterest](#gmscore-support-for-pinterest) | Enables Google sign-in and push registration through microG-RE when available. Email sign-in remains available. |  |
| [Hide Create nav button](#hide-create-nav-button) | Hides the "+" (create Pin) navigation button, when enabled in Morphe settings. |  |
| [Hide Notifications nav button](#hide-notifications-nav-button) | Hides the notifications navigation button, when enabled in Morphe settings. |  |
| [Hide Search nav button](#hide-search-nav-button) | Hides the search navigation button, when enabled in Morphe settings. |  |
| [Hide ad views](#hide-ad-views) | Collapses Pinterest's ad-only views, so no ad chrome is drawn even if the app builds one. Follows the "Disable ads" switch. |  |
| [Hide comments](#hide-comments) | Hides the pin comments section, the comment preview and the comments button, when the matching Morphe setting is enabled. |  |
| [Hide greeting header buttons](#hide-greeting-header-buttons) | Hides the create and inbox buttons in the home feed header, when the matching Morphe settings are enabled. |  |
| [Hide repeat Save in saved pin menus](#hide-repeat-save-in-saved-pin-menus) | Hides Save on long press for pins already on a board you own or collaborate on when viewing saved pins. Open the pin to save it to another board. |  |
| [Hide save for later tooltip](#hide-save-for-later-tooltip) | Always hides the save-for-later education popup without disabling the Save button. |  |
| [Hide screenshot share menu](#hide-screenshot-share-menu) | Removes the panel Pinterest opens after a screenshot, and stops it watching for screenshots where possible. |  |
| [Hide search history](#hide-search-history) | Hides the "Recent searches" section on the search screen and below the search bar. Pinterest still logs searches server-side. |  |
| [Keep Home feed](#keep-home-feed) | Keeps the Home feed when returning to Home instead of refreshing automatically. Pull-to-refresh remains available. Off by default and in the recommended preset; enable it in Morphe settings. |  |
| [Morphe runtime names](#morphe-runtime-names) | Resolves the class Pinterest builds its toasts with, so Morphe's messages look like the app's own. |  |
| [Morphe settings entry](#morphe-settings-entry) | Adds the "Morphe" item to the Account Settings list to open the toggle screen. |  |
| [Morphe settings screen (label)](#morphe-settings-screen-label) | Renames the reused string resource for the "Morphe" entry in Settings, across all languages. |  |
| [Morphe settings screen (manifest)](#morphe-settings-screen-manifest) | Registers the Morphe settings Activity in the manifest, with an intent-filter for the morphe:// scheme. |  |
| [Neutralize advertising ID](#neutralize-advertising-id) | Returns an empty Google Advertising ID and forces "limit ad tracking", without crashing the app. |  |
| [Open links in the default browser](#open-links-in-the-default-browser) | Opens links in the phone's default browser instead of Pinterest's in-app browser, when the matching Morphe setting is enabled. |  |
| [Quick save to profile](#quick-save-to-profile) | Tap Save to add or remove a Pin from your profile. Press and hold Save on an open Pin to choose a board. |  |
| [Repair Firebase registration](#repair-firebase-registration) | Uses the original Pinterest certificate fingerprint in Firebase Installations requests to help a re-signed app register for push notifications. |  |
| [Sanitize copied links](#sanitize-copied-links) | Turns the pin.it link that "Copy link" copies, whose slug identifies who shared it, into the plain pin link. Switchable from Morphe settings. |  |
| [Sanitize shared links](#sanitize-shared-links) | Strips tracking parameters from the link on the Android share sheet and resolves pin.it short links to the plain pin link. Switchable from Morphe settings. |  |
| [Set pin as wallpaper](#set-pin-as-wallpaper) | Adds a "Set as wallpaper" option to the pin menu, which downloads the image and sets it as the device wallpaper. |  |
| [Show Create in the bottom bar](#show-create-in-the-bottom-bar) | Moves Pinterest's Create button from the Home header to the bottom navigation. |  |
| [Show Messages in the bottom bar](#show-messages-in-the-bottom-bar) | Moves Pinterest's Inbox from the Home header to the bottom navigation. |  |
| [Show image download button](#show-image-download-button) | Adds an image download action before Save, with a separate row when space is limited. |  |
| [Show pin image information](#show-pin-image-information) | Shows optional image dimensions and format below the image or instead of like/comment actions. |  |
| [Use the system share sheet](#use-the-system-share-sheet) | Opens the Android system share sheet instead of Pinterest's in-app share sheet, when the matching Morphe setting is enabled. |  |

</details>

<details open>
<summary>📦 getConf&nbsp;&nbsp;•&nbsp;&nbsp;2 patches</summary>
<br>

**🎯 Supported versions:**

| 3.7.0 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [Disable license check](#disable-license-check) | Stops the Google Play license check that closes the app when it isn't installed from Play. |  |
| [Remove ads](#remove-ads) | Stops every AdMob ad (banners, interstitials, rewarded and native ads) from loading. |  |

</details>

<details open>
<summary>📦 Website to Widget&nbsp;&nbsp;•&nbsp;&nbsp;3 patches</summary>
<br>

**🎯 Supported versions:**

| 1.1.5 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [Disable license check](#disable-license-check) | Stops the Google Play license check that closes the app when it isn't installed from Play. |  |
| [Remove setup nags](#remove-setup-nags) | Hides the dashboard warning that nags you to change battery and autostart settings. |  |
| [Unlock Pro](#unlock-pro) | Unlocks every Pro feature without a purchase. |  |

</details>

<details open>
<summary>📦 Virtual Master&nbsp;&nbsp;•&nbsp;&nbsp;2 patches</summary>
<br>

**🎯 Supported versions:**

| 3.2.91 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [No ROM update prompt](#no-rom-update-prompt) | Stops the "update the app" / Google Play update flow that appears when downloading a ROM that asks for a newer app version. |  |
| [Unlock VIP (experimental)](#unlock-vip-experimental) | Makes the app treat the current account as a VIP member (unlocks VIP features and removes ads). The VIP status value is a best guess; if it has no effect, the real value needs to be captured on-device. |  |

</details>

<details open>
<summary>📦 Subway Surfers&nbsp;&nbsp;•&nbsp;&nbsp;14 patches</summary>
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
| [Subway Surfers Remove In-Run Bonus Offers](#subway-surfers-remove-in-run-bonus-offers) | Removes the flashing "GET" bonus offer buttons (score multiplier, coin doubler, shield, ...) that pop up during runs. Optionally applies the offered bonus automatically instead, without pausing. | • Apply the bonus automatically |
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
<summary>📦 Hidden Settings&nbsp;&nbsp;•&nbsp;&nbsp;2 patches</summary>
<br>

**🎯 Supported versions:**

| 7.50 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [Remove ads](#remove-ads) | Stops every AdMob ad (banners, interstitials, rewarded and native ads) from loading. |  |
| [Unlock Premium](#unlock-premium) | Unlocks Premium (and with it, no ads) without a purchase. |  |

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

<details open>
<summary>📦 Screw 3D&nbsp;&nbsp;•&nbsp;&nbsp;3 patches</summary>
<br>

**🎯 Supported versions:**

| 1.5.1 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [Screw 3D Free IAP](#screw-3d-free-iap) | Unlocks purchasable content (remove-ads, VIP/pass bundles, cosmetics and other one-time unlocks) without paying. |  |
| [Screw 3D Remove Ads](#screw-3d-remove-ads) | Removes banner and interstitial ads. Rewarded videos still work, so their rewards remain available. |  |
| [Screw 3D VIP](#screw-3d-vip) | Unlocks the VIP / premium season pass and its perks without a purchase. |  |

</details>

<!-- PATCHES_END -->

#### How to use these patches

Click here to add these patches to Morphe: https://morphe.software/add-source?github=Huskydude422/morphe-patches

Or manually add this repository url as a patch source in Morphe: https://github.com/Huskydude422/morphe-patches

### 🛠️ Building

To build Morphe Patches,
you can follow the [Morphe documentation](https://github.com/MorpheApp/morphe-documentation).

## 📜 License

Morphe Patches is licensed under the [GNU General Public License v3.0](LICENSE)
