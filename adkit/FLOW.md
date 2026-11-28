# How adkit works

A walk through the module, from app launch to an ad on screen. Read it with the sample app open: every step below
has a matching line in Logcat (tag `AdKit`, debug builds), shown in [Reading the logs](#9-reading-the-logs).

1. [The pieces](#1-the-pieces)
2. [App start](#2-app-start)
3. [The gate every request goes through](#3-the-gate-every-request-goes-through)
4. [Banner and native slots](#4-banner-and-native-slots)
5. [Interstitials: the two interval modes and the loading dialog](#5-interstitials)
6. [App open and rewarded](#6-app-open-and-rewarded)
7. [Offline launch and reconnect](#7-offline-launch-and-reconnect)
8. [Remote Config keys](#8-remote-config-keys)
9. [Reading the logs](#9-reading-the-logs)
10. [Where to change what](#10-where-to-change-what)

---

## 1. The pieces

```mermaid
flowchart LR
    App["App code<br/>Application, screens"] --> AdKit["AdKit<br/>entry point"]
    AdKit --> Slots["InlineSlots<br/>banners + natives"]
    AdKit --> Inter["Interstitials"]
    AdKit --> Open["AppOpenAds"]
    AdKit --> Rew["RewardedAds"]
    Slots --> Binding["SlotBinding<br/>one per slot view"] --> View["AdSlotView<br/>BannerSlotView / NativeSlotView"]
    Inter --> Engine["FullScreenEngine<br/>cache, load, show"]
    Open --> Engine
    Rew --> Engine
    Engine --> Dialog["LoadingAdDialog"]
    Slots -.-> Gate
    Engine -.-> Gate
    Gate["AdGate<br/>ad-free, flag, format, unit id"] -.-> Flags["FlagSource<br/>Firebase Remote Config"]
    Slots -.-> Consent["ConsentGate<br/>Google UMP"]
    Engine -.-> Consent
    Slots -.-> Sdk["SdkStarter<br/>MobileAds.initialize once"]
    Engine -.-> Sdk
    Net["NetworkWatcher"] -.->|back online| AdKit
    Fg["AppForegroundWatcher"] -.->|app returns| Open
```

| File | Its job |
|---|---|
| `AdKit.kt` | Entry point (`AdKit.init`, `AdKit.slots`, `.interstitials`, `.appOpen`, `.rewarded`, `.consent`) and the shared state (`AdKitCore`) |
| `AdKitConfig.kt` | Everything the app gives once: app id, test units, ad-free check, flags, analytics, timeouts, dialog |
| `AdFormat.kt` | The Long codes 0–10 of inline formats |
| `placement/AdPlacement.kt` | `Inline`, `Interstitial`, `AppOpen`, `Rewarded` (a key each; Remote Config keys built from it), `InterstitialInterval`, `LoadingDialog` |
| `placement/ReloadPolicy.kt` | What a slot does after its ad was seen |
| `gate/AdGate.kt` | Ad-free → flag → format → unit id, for every request |
| `consent/ConsentGate.kt` | UMP: gather on launch, check before every request, privacy options |
| `flags/FirebaseFlagSource.kt` | Remote Config fetch, real-time updates, refetch after an offline launch |
| `internal/SdkStarter.kt` | Starts the Ads SDK once, on the first request consent allows |
| `internal/NetworkWatcher.kt` | Tells the module when the internet comes back |
| `internal/AppForegroundWatcher.kt` | Foreground / background, top activity (app open, held shows) |
| `slot/InlineSlots.kt` | Banner / native cache and the request logic |
| `slot/SlotBinding.kt` | One slot view on one screen: renders states, watches width, refresh timer, lifecycle |
| `ui/AdSlotView.kt` | The XML containers (`AdSlotView` any format, `BannerSlotView`, `NativeSlotView`); shimmer, banner, native, collapse |
| `ui/NativeAdBinder.kt` | Fills `adkit_native_small/medium/large.xml` with a native ad |
| `fullscreen/FullScreenEngine.kt` | Load, cache per ad unit, loading dialog, timeout, background hold, show, callbacks |
| `fullscreen/Interstitials.kt` | Interval gate (time or clicks) + `showOnAction` |
| `fullscreen/AppOpenAds.kt` | Splash app open + app open on return to foreground |
| `fullscreen/RewardedAds.kt` | Rewarded and rewarded interstitial |

---

## 2. App start

```mermaid
sequenceDiagram
    participant App as Application
    participant Kit as AdKit
    participant RC as Remote Config
    participant Splash
    participant UMP as Consent (UMP)
    participant SDK as Ads SDK
    participant Home

    App->>Kit: AdKit.init(config)
    Kit->>RC: fetchAndActivate (async)
    Note over Kit,SDK: The Ads SDK is NOT started here
    Splash->>UMP: consent.gatherOnLaunch()
    UMP-->>Splash: form only if an answer is missing, then the result
    Splash->>Kit: awaitFlags(3 s)
    Splash->>Kit: appOpen.showOnSplash()
    Kit->>SDK: first request → MobileAds.initialize (once)
    SDK-->>Splash: app open ad (≤ 12 s) or nothing
    Splash->>Home: open Home when the ad closes (or at once)
    Home->>Kit: slot.attach(...) / preload(...)
```

1. **`Application.onCreate` → `AdKit.init`** stores the config, starts the Remote Config fetch, registers the
   network and foreground watchers. Nothing is requested yet.
2. **Splash → `consent.gatherOnLaunch`** on every launch. UMP refreshes the stored consent and shows its form only
   when the user still has to answer (debug builds act as if in the EEA, so you see it).
3. **`AdKit.awaitFlags(3_000)`** waits for Remote Config (or 3 s), so the first ad uses fresh flags.
4. **`appOpen.showOnSplash`** loads the splash app open ad within the splash timeout. This first request starts
   the Ads SDK (after consent, never before). `onDone` opens Home after the ad, or at once without one.
5. **Home** attaches its slots and preloads the interstitial and rewarded ads.

---

## 3. The gate every request goes through

Every banner, native and full-screen request passes these steps in this order. The first one that says no ends
the request, and the slot collapses (or `onContinue(false)` runs).

```mermaid
flowchart TD
    R["request"] --> A{"ad-free?<br/>AdKitConfig.isAdFree"}
    A -->|yes| X1["no ad · no consent form · cached ads destroyed"]
    A -->|no| B{"placement on?<br/>&lt;key&gt;_enabled, format ≠ 0"}
    B -->|no| X2["no ad"]
    B -->|yes| C{"ad unit id?<br/>test unit in debug"}
    C -->|none| X3["no ad"]
    C -->|yes| D{"cached ad that fits?"}
    D -->|yes| S["show it (even offline)"]
    D -->|no| E{"internet?"}
    E -->|no| X4["keep the old ad, or collapse<br/>retried when the network is back"]
    E -->|yes| F{"consent allows ads?<br/>may show the form on this screen"}
    F -->|no| X5["no ad"]
    F -->|yes| G["start SDK once → load → show"]
```

Ad-free and the flag come **before** the cache: a user who just bought premium, or a placement switched off in
Remote Config, never gets a cached ad.

---

## 4. Banner and native slots

### One placement, one XML container, one line of code

```kotlin
val homeTop = AdPlacement.Inline("home_top")              // in Placements
```

```xml
<com.adkit.ui.AdSlotView android:id="@+id/topAd" android:layout_width="match_parent" android:layout_height="wrap_content" />
```

```kotlin
binding.topAd.attach(this /* or viewLifecycleOwner */, Placements.homeTop)
```

### Which ad loads: the Remote Config Long

`<key>_format` (here `home_top_format`) picks the format at request time:
`0` off · `1` anchored · `2` inline fixed · `3` inline adaptive · `4` large anchored · `5` collapsible bottom ·
`6` collapsible top · `7` native small · `8` native medium · `9` native large · `10` medium rectangle.

The container decides what it may show and its default when Remote Config has no value (or an unknown one):

| Container | Shows | Default |
|---|---|---|
| `AdSlotView` | any code, so one container switches between banner and native in production | 3, inline adaptive banner |
| `BannerSlotView` | banner codes only (a native code falls back to the default) | 3 |
| `NativeSlotView` | native codes only (a banner code falls back to the default) | 8, native medium |

The ad unit comes from `<key>_banner_id` or `<key>_native_id`, else the shared `admob_banner_id` /
`admob_native_id`. A real-time Remote Config change switches the containers on screen at once.

### What attach does

```mermaid
stateDiagram-v2
    [*] --> Loading: attach / request
    Loading --> Ready: ad loaded (shown)
    Ready --> Seen: impression
    Seen --> Loading: next visit (FreshAfterImpression)
    Seen --> Seen: silent refresh (Refresh), new ad swaps in
    Loading --> Unavailable: off / offline / no fill / no consent
    Unavailable --> Loading: network back · screen visible again · flags changed
```

- `Loading` → shimmer of the format's size; `Ready` / `Seen` → the ad; `Unavailable` → the slot collapses (GONE).
- **Width:** banners are sized to the slot. When its width changes (rotation without recreation, split screen) the
  slot is cleared and a banner for the new width is requested; the old one is kept, so turning back shows it again.
- **Reload policy** (on the placement): `FreshAfterImpression` (default, new ad on the next visit), `ReuseShownAd`
  (lists), `Refresh(seconds)` (silent swap while visible, the old ad stays if the reload fails).
- **Release:** when the screen is destroyed the slot lets go of the ad; the cache keeps it or drops it by policy.
- **Lists:** `attach(owner, placement, instance = "row_$position")` in `onBindViewHolder`, `handle.detach()` in
  `onViewRecycled`.

---

## 5. Interstitials

### The click flow

```mermaid
flowchart TD
    C["button click → showOnAction(activity, placement) { onContinue }"] --> G1{"ad-free / off / no unit?"}
    G1 -->|yes| N["onContinue(false) at once"]
    G1 -->|no| M{"placement.interval"}
    M -->|Time| T{"time since the last<br/>dismissed interstitial<br/>≥ seconds?"}
    M -->|Clicks| K{"skipped clicks<br/>≥ clicks?"}
    T -->|no| N
    K -->|"no (count +1)"| N
    T -->|yes| L
    K -->|yes| L
    L{"ad preloaded?"} -->|yes| D1{"loadingDialog = ALWAYS?"}
    L -->|no| CS{"online + consent?"}
    CS -->|no| N
    CS -->|yes| D2{"loadingDialog ≠ NONE?"}
    D2 -->|yes| LD["'Loading ad…' dialog while it loads<br/>(timeout 7 s)"]
    D2 -->|no| LQ["load without a dialog"]
    D1 -->|yes| AD["'Loading ad…' dialog ≥ 800 ms"]
    D1 -->|no| SH
    LD --> SH
    LQ --> SH
    AD --> SH["show the ad<br/>(held until the app is in the foreground)"]
    SH --> DIS["user closes it → timer starts / count resets → next ad preloads"]
    DIS --> Y["onContinue(true)"]
```

`onContinue` always runs exactly once: at once when no ad shows, after the ad is closed when one does. Put the
navigation there.

### Mode 1: time interval

```kotlin
val openList = AdPlacement.Interstitial("open_list", InterstitialInterval.Time(seconds = 30))
```

```
click 1  → ad → closed at 0:00 ─ timer 30 s starts
click 2  at 0:10 → no ad (20 s left)
click 3  at 0:25 → no ad (5 s left)
click 4  at 0:40 → ad → closed at 0:45 ─ timer restarts
```

- The first click of the session shows an ad.
- The timer starts when the ad is **dismissed**, not when it shows.
- One timer for all interstitials: an ad from any placement restarts it, and each placement compares it to its own
  seconds. Two buttons never show ads back to back.

### Mode 2: click counter

```kotlin
val openDetail = AdPlacement.Interstitial("open_detail", InterstitialInterval.Clicks(3))
```

```
Clicks(3): click 1, 2, 3 → no ad · click 4 → ad · click 5, 6, 7 → no ad · click 8 → ad …
```

- Counted per placement (each button its own count). `Clicks(0)` = an ad on every click.

### Both modes

- If the click that should show an ad gets none (no fill, offline, timeout), the timer / count is **not** reset:
  the next click tries again.
- Remote Config `<key>_interval` changes the number without an update: the seconds of a `Time` placement, the
  clicks of a `Clicks` placement. The mode itself is set in `Placements`.
- `AdKit.interstitials.nextAd(placement)` tells where a placement stands (`OnNextClick`, `AfterSeconds(n)`,
  `AfterClicks(n)`, `Never`). The sample shows it live on Home.
- `AdKit.interstitials.show(...)` shows without the gate (e.g. a splash interstitial); its ad still starts the timer.

### Where the loading dialog is set

| What | Where |
|---|---|
| **When** it shows | `AdPlacement.Interstitial(..., loadingDialog = LoadingDialog.WHILE_LOADING)` (default), `ALWAYS` or `NONE` |
| How long it may wait for the ad | `AdKitConfig(loadTimeoutMs = 7_000)` |
| Its **look** | add `res/layout/adkit_dialog_loading.xml` (and/or the string `adkit_loading_ad`) to the app: same name overrides the module's |

Once shown, the dialog stays at least 0.8 s so it never just flashes.

- `WHILE_LOADING`: only when the ad wasn't preloaded; a preloaded ad shows at once.
- `ALWAYS`: also before a preloaded ad, so the user is told an ad is coming (the sample's `open_list`).
- `NONE`: never; used by app open ads.

---

## 6. App open and rewarded

**App open:** `AdKit.appOpen.enable(placement, skipOn = setOf(SplashActivity::class.java))` once in `Application`.
When the app returns to the foreground it shows the cached ad unless: another full-screen ad or the consent form is
on screen, the screen is in `skipOn`, the user is coming back from an ad click, or the cooldown
(`<key>_cooldown_seconds`) hasn't passed. Without a cached ad it only loads one for next time (never a late ad over
a screen in use). `skipNextForeground()` before opening a file picker or share sheet.

**Rewarded:** only on the user's tap. `AdKit.rewarded.show(activity, placement, onReward = { … }) { result -> }`
with `result` = `EARNED`, `CLOSED_WITHOUT_REWARD` or `NOT_AVAILABLE` (tell the user to try later).

---

## 7. Offline launch and reconnect

### The app starts without internet

| Step | What happens |
|---|---|
| Remote Config | The fetch fails at once; the **last activated values** (or the XML defaults on a first install) are used. The splash doesn't wait. |
| Consent | The update fails. Stored consent from an earlier session still applies (`canRequestAds`); a first install has none yet. |
| Splash app open | Skipped at once (offline), Home opens. |
| Home slots | Collapse at once, no shimmer flash (nothing cached). |
| Preloads | Can't go out; remembered. |
| Interstitial on a click | `onContinue(false)` at once, navigation isn't blocked. A cached ad would still show. |

### The internet comes back while Home is open

`NetworkWatcher` sees a validated connection (after 1 s to settle) and the module catches up **live**, without
waiting for the next navigation:

1. **Consent:** the update missed at launch runs now (the form shows only if an answer is required). On a first
   install the slots' own requests gather consent on Home and show the form.
2. **Remote Config:** fetched again; changed keys switch the slots on screen.
3. **Slots on the visible screen** that went empty (offline, failed, no consent) request again → shimmer → ad.
4. **Slots on screens in the back stack** request when their screen becomes visible again.
5. **Preloads** (interstitial, rewarded, app open) that couldn't go out load now.

A slot that shows a cached ad when the network drops keeps it; a `Refresh` slot that can't refresh keeps its ad and
tries again a full period later.

---

## 8. Remote Config keys

Every key is built from the placement's key; a placement declares nothing else.

| Key | Type | Meaning |
|---|---|---|
| `<inline key>_format` | Long | 0–10, see [section 4](#which-ad-loads-the-remote-config-long). Missing → the container's default |
| `<inline key>_banner_id`, `<inline key>_native_id` | String | this placement's ad units |
| `<key>_id` | String | a full-screen placement's ad unit |
| `admob_banner_id`, `admob_native_id`, `admob_interstitial_id`, `admob_app_open_id`, `admob_rewarded_id`, `admob_rewarded_interstitial_id` | String | shared ad units, used when a placement has no own id |
| `<key>_enabled` | Boolean | full-screen placement on/off (missing → on) |
| `<interstitial key>_interval` | Long | seconds (`Time`) or clicks without an ad (`Clicks`) |
| `<app open key>_cooldown_seconds` | Long | minimum time since the last full-screen ad (missing → 30) |

Debug builds ignore the ad unit keys and use Google's test units. Set defaults in
`res/xml/remote_config_defaults.xml`; the console wins over them.

---

## 9. Reading the logs

Filter Logcat by `AdKit`. A real run of the sample (trimmed):

```
consent: OBTAINED, canRequestAds=true                      ← splash, consent refreshed
SDK: initializing (testUnits=true)                         ← first request, after consent
event adkit_loaded [splash_app_open/app_open]
app_open[splash_app_open]: showing
detail_bottom: loading Spec(format=BANNER_INLINE_FIXED, …, widthDp=360, maxHeightDp=132, …)
event adkit_impression [detail_bottom/banner_inline_fixed]
detail_bottom: refresh period over, reloading silently     ← Refresh(60), 60 s after the impression
interstitial[open_list]: time interval, 23s left, no ad    ← time mode, inside the 30 s
interstitial[open_detail]: click counter, skipped 3 of 3, no ad
interstitial[open_detail]: showing                         ← 4th click
event adkit_dismissed [open_detail/interstitial]
```

After an offline launch, when the internet comes back you should see:

```
network: back online
consent: back online, running the consent update missed at launch   ← only if stored consent allows ads
RemoteConfig: back online after a failed fetch, fetching again
home_top: back online, requesting again
```

`event adkit_*` lines are the analytics events (sent to Firebase in release when `FirebaseAdAnalytics` is enabled).

---

## 10. Where to change what

| I want to… | Change |
|---|---|
| Switch a container from banner to native, or change the size | Remote Config `<key>_format` (container must be an `AdSlotView` to take both) |
| Turn an ad off | Remote Config `<key>_format = 0` (inline) or `<key>_enabled = false` (full-screen) |
| Interstitial after every N skipped clicks | `InterstitialInterval.Clicks(N)`; tune with `<key>_interval` |
| Interstitial at most once per X seconds | `InterstitialInterval.Time(X)`; tune with `<key>_interval` |
| Show / hide the loading dialog | `loadingDialog` on the interstitial placement |
| Restyle the loading dialog | app `res/layout/adkit_dialog_loading.xml` |
| Restyle native ads | app `res/layout/adkit_native_{small,medium,large}.xml` (same ids), or the `adkit_*` colors |
| Premium bought / restored | `AdKit.onAdFreeChanged()` |
| Privacy settings entry | `AdKit.consent.isPrivacyOptionsRequired(context)` → `AdKit.consent.showPrivacyOptions(activity) { }` |
| Count ads (session premium) | `AdKit.fullScreenListener = object : FullScreenListener { … }` |
| Real ad units for release | `useTestUnits = false` + the `admob_*_id` keys in Remote Config, real app id in `strings.xml` |
