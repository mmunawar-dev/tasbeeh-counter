# adkit

One Android library module for everything ads need: Google UMP consent, Remote Config-driven placements, banner and
native containers for XML layouts, interstitial, app open and rewarded ads. Built on the **Google Mobile Ads Next-Gen
SDK** (`ads-mobile-sdk` 1.6.0) and UMP 4.0.0, with one entry point, `AdKit`.

**How it works, step by step with diagrams: [FLOW.md](FLOW.md).**

## 1. Setup (once)

```kotlin
// settings.gradle.kts
include(":adkit")
// app/build.gradle.kts
implementation(project(":adkit"))
```

```xml
<!-- AndroidManifest.xml: UMP and mediation adapters read the app id here -->
<meta-data android:name="com.google.android.gms.ads.APPLICATION_ID" android:value="@string/admob_app_id" />
```

```kotlin
// Application.onCreate
AdKit.init(
    this,
    AdKitConfig(
        appId = getString(R.string.admob_app_id),
        useTestUnits = BuildConfig.DEBUG,                  // Google test units in debug
        flags = FirebaseFlagSource(R.xml.remote_config_defaults, if (BuildConfig.DEBUG) 0 else 3_600),
        isAdFree = { Premium.isActive(this) },             // checked before anything else
        analytics = FirebaseAdAnalytics(this, enabled = !BuildConfig.DEBUG),
        consentDebugEea = BuildConfig.DEBUG,               // test the consent form anywhere
        logging = BuildConfig.DEBUG,                       // Logcat tag "AdKit"
    )
)
AdKit.appOpen.enable(Placements.resumeAppOpen, skipOn = setOf(SplashActivity::class.java))
```

## 2. Placements: a key, nothing else

```kotlin
object Placements {
    val homeTop = AdPlacement.Inline("home_top")                                   // banner or native
    val detailBottom = AdPlacement.Inline("detail_bottom", reload = ReloadPolicy.Refresh(60))
    val listRow = AdPlacement.Inline("list_row", reload = ReloadPolicy.ReuseShownAd)
    val openDetail = AdPlacement.Interstitial("open_detail", InterstitialInterval.Clicks(3))
    val openList = AdPlacement.Interstitial("open_list", InterstitialInterval.Time(30), loadingDialog = LoadingDialog.ALWAYS)
    val splashAppOpen = AdPlacement.AppOpen("splash_app_open")
    val resumeAppOpen = AdPlacement.AppOpen("app_open")
    val unlockBonus = AdPlacement.Rewarded("unlock_bonus")
}
```

The module reads Remote Config at request time, under keys built from the placement key:

| Key | Type | Meaning |
|---|---|---|
| `<key>_format` | Long | inline: what loads (table below). Missing → the container's default |
| `<key>_banner_id`, `<key>_native_id` | String | inline ad units; else `admob_banner_id`, `admob_native_id` |
| `<key>_id` | String | full-screen ad unit; else `admob_interstitial_id`, `admob_app_open_id`, `admob_rewarded_id` |
| `<key>_enabled` | Boolean | full-screen on/off (missing → on) |
| `<key>_interval` | Long | interstitial: seconds (`Time`) or clicks without an ad (`Clicks`) |
| `<key>_cooldown_seconds` | Long | app open: minimum time since the last full-screen ad (missing → 30) |

| code | `<key>_format` | | code | `<key>_format` |
|---|---|---|---|---|
| 0 | off (container collapses) | | 6 | collapsible banner, top |
| 1 | anchored adaptive banner | | 7 | native small |
| 2 | inline fixed banner (max height) | | 8 | native medium |
| 3 | inline adaptive banner | | 9 | native large |
| 4 | large anchored banner | | 10 | medium rectangle 300x250 |
| 5 | collapsible banner, bottom | | | |

Debug builds ignore the ad unit keys and use Google's test units.

## 3. XML containers

| View | Shows | Without `<key>_format` |
|---|---|---|
| `com.adkit.ui.AdSlotView` | any code: banner **or** native in one container | code 3, inline adaptive banner |
| `com.adkit.ui.BannerSlotView` | banner codes only | code 3 |
| `com.adkit.ui.NativeSlotView` | native codes only | code 8, native medium |

```xml
<com.adkit.ui.AdSlotView
    android:id="@+id/topAd"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    app:adkit_bannerMaxHeight="100dp" />   <!-- optional, inline fixed banners only (default 132dp) -->
```

## 4. Screens: one call each

```kotlin
// Banner / native container (activity: this, fragment: viewLifecycleOwner)
binding.topAd.attach(this, Placements.homeTop)

// List rows: one instance per row; attaching again on rebind is fine
holder.binding.adSlot.attach(owner, Placements.listRow, instance = "row_$position")

// Interstitial on a click: interval gate, consent, loading dialog and timeout inside.
// The callback runs once: at once without an ad, after the ad when one shows.
AdKit.interstitials.showOnAction(this, Placements.openDetail) { openDetail() }
AdKit.interstitials.preload(Placements.openDetail)

// Rewarded, on the user's tap only
AdKit.rewarded.show(this, Placements.unlockBonus, onReward = { unlock() }) { result -> }

// Splash, every launch
AdKit.consent.gatherOnLaunch(this) {
    lifecycleScope.launch {
        AdKit.awaitFlags(3_000)
        AdKit.appOpen.showOnSplash(this@SplashActivity, Placements.splashAppOpen) { openHome() }
    }
}

// Settings
if (AdKit.consent.isPrivacyOptionsRequired(context)) AdKit.consent.showPrivacyOptions(activity) { }

// After a purchase / restore
AdKit.onAdFreeChanged()
```

## 5. Options, all on the placement

- `AdPlacement.Inline(reload = …)`: `FreshAfterImpression` (default, a new ad on the next visit), `ReuseShownAd`
  (lists), `Refresh(seconds)` (silent swap while visible; turn off the unit's own refresh in AdMob).
- `AdPlacement.Interstitial(interval, loadingDialog = …)`: `InterstitialInterval.Time(seconds)` or
  `InterstitialInterval.Clicks(clicks)`; `LoadingDialog.WHILE_LOADING` (default), `ALWAYS` or `NONE`.
- `AdPlacement.Rewarded(kind = RewardedKind.REWARDED_INTERSTITIAL)` for rewarded interstitials.

## 6. Styling

Add a resource with the same name to the app to override the module's: `adkit_native_small.xml`,
`adkit_native_medium.xml`, `adkit_native_large.xml` (keep the ids `adkit_headline`, `adkit_body`, `adkit_cta`,
`adkit_icon`, `adkit_media`, `adkit_advertiser`, `adkit_badge`), `adkit_dialog_loading.xml`, the `adkit_*` colors and
the string `adkit_loading_ad`. Keep the "Ad" badge, headline and AdChoices visible, and no app UI over any ad.

## 7. Analytics

Firebase events are named `<placement>_<action>`: `open_list_impression`, `home_top_click`,
`splash_app_open_dismiss`… Actions: `request`, `load`, `failed`, `impression`, `click`, `shown`, `dismiss`,
`show_failed`, `reward`. Each has the params `placement`, `ad_format`, `screen`. The name is always one Firebase
accepts (a-z, 0-9, `_`, 40 characters max): a placement key with other characters or over 28 characters is cleaned
and cut, with a warning in Logcat (`AdAnalytics.eventName` gives the exact name). Logcat keeps the module's own names
(`event adkit_impression [open_list/interstitial]`). The SDK's paid event goes to Firebase as the standard
`ad_impression` with `value` and `currency`.
