package com.adkit.placement

/**
 * A place in the app that shows an ad, declared once by its [key] (usually in an `object Placements`).
 *
 * Nothing else is passed: the module reads Remote Config at request time, under keys built from [key]
 * (missing keys fall back as noted):
 *
 * | Placement      | Remote Config keys                                                                       |
 * |----------------|------------------------------------------------------------------------------------------|
 * | [Inline]       | `<key>_format` (Long, [com.adkit.AdFormat] code) · `<key>_banner_id` / `<key>_native_id` |
 * | [Interstitial] | `<key>_enabled` · `<key>_id` · `<key>_interval` (Long: seconds or clicks)                |
 * | [AppOpen]      | `<key>_enabled` · `<key>_id` · `<key>_cooldown_seconds` (Long, default 30)               |
 * | [Rewarded]     | `<key>_enabled` · `<key>_id`                                                             |
 *
 * A placement's own ad unit key falls back to the shared one of its format: [BANNER_ID], [NATIVE_ID],
 * [INTERSTITIAL_ID], [APP_OPEN_ID], [REWARDED_ID], [REWARDED_INTERSTITIAL_ID]. `<key>_enabled` defaults to true.
 * Debug builds ([com.adkit.AdKitConfig.useTestUnits]) ignore the ad unit keys and use Google's test units.
 */
sealed class AdPlacement(val key: String) {

    /** Remote Config Boolean switching a full-screen placement on or off (missing → on). */
    val enabledKey: String get() = "${key}_enabled"

    /** Remote Config String with this placement's own ad unit id. */
    val idKey: String get() = "${key}_id"

    /**
     * A banner or native ad inside a screen, shown by an [com.adkit.ui.AdSlotView] (any format),
     * [com.adkit.ui.BannerSlotView] or [com.adkit.ui.NativeSlotView].
     *
     * `<key>_format` picks what loads: every banner type or a small / medium / large native ([com.adkit.AdFormat]),
     * 0 hides the slot. Without a value, the slot view decides: a banner for `BannerSlotView` and `AdSlotView`, a
     * medium native for `NativeSlotView`.
     *
     * @property reload what happens after the ad was seen, see [ReloadPolicy].
     */
    class Inline(
        key: String,
        val reload: ReloadPolicy = ReloadPolicy.FreshAfterImpression,
    ) : AdPlacement(key) {
        /** Remote Config Long: the [com.adkit.AdFormat] code. */
        val formatKey: String get() = "${key}_format"

        /** Remote Config String: this placement's banner ad unit (else [BANNER_ID]). */
        val bannerIdKey: String get() = "${key}_banner_id"

        /** Remote Config String: this placement's native ad unit (else [NATIVE_ID]). */
        val nativeIdKey: String get() = "${key}_native_id"
    }

    /**
     * An interstitial shown after a user action ([com.adkit.fullscreen.Interstitials.showOnAction]).
     *
     * @property interval how often: [InterstitialInterval.Time] or [InterstitialInterval.Clicks]. Remote Config
     *   `<key>_interval` overrides its number.
     * @property loadingDialog when the "Loading ad…" dialog shows, see [LoadingDialog].
     */
    class Interstitial(
        key: String,
        val interval: InterstitialInterval,
        val loadingDialog: LoadingDialog = LoadingDialog.WHILE_LOADING,
    ) : AdPlacement(key) {
        /** Remote Config Long: seconds for [InterstitialInterval.Time], clicks for [InterstitialInterval.Clicks]. */
        val intervalKey: String get() = "${key}_interval"
    }

    /**
     * An app open ad, shown when the app returns to the foreground ([com.adkit.fullscreen.AppOpenAds.enable]) or on
     * the splash ([com.adkit.fullscreen.AppOpenAds.showOnSplash]).
     */
    class AppOpen(key: String) : AdPlacement(key) {
        /** Remote Config Long: minimum seconds since the last full-screen ad (missing → 30). */
        val cooldownKey: String get() = "${key}_cooldown_seconds"
    }

    /** A rewarded ad ([RewardedKind.REWARDED]) or rewarded interstitial, shown when the user asks for the reward. */
    class Rewarded(
        key: String,
        val kind: RewardedKind = RewardedKind.REWARDED,
    ) : AdPlacement(key)

    override fun toString(): String = "${javaClass.simpleName}($key)"

    companion object {
        /** Shared Remote Config keys with the ad unit of each format, used when a placement has no own id. */
        const val BANNER_ID = "admob_banner_id"
        const val NATIVE_ID = "admob_native_id"
        const val INTERSTITIAL_ID = "admob_interstitial_id"
        const val APP_OPEN_ID = "admob_app_open_id"
        const val REWARDED_ID = "admob_rewarded_id"
        const val REWARDED_INTERSTITIAL_ID = "admob_rewarded_interstitial_id"
    }
}

enum class RewardedKind { REWARDED, REWARDED_INTERSTITIAL }

/**
 * How often an interstitial placement shows on `showOnAction`.
 *
 * In both modes a click whose ad fails (no fill, offline, timeout) doesn't restart the timer or the count: the next
 * click tries again. Counts and timers live for the app session.
 */
sealed interface InterstitialInterval {

    /**
     * Time interval: the first click shows an ad. When an ad is dismissed a timer of [seconds] starts; clicks during
     * it show no ad, the first click after it shows the next one.
     * ```
     * Time(30): click → ad → dismissed (timer 30 s) → clicks for 30 s: no ad → next click → ad → …
     * ```
     * The timer is shared by all interstitials (an ad from any of them restarts it), each one comparing it to its own
     * [seconds], so two buttons never show interstitials back to back.
     */
    data class Time(val seconds: Long) : InterstitialInterval

    /**
     * Click counter: [clicks] clicks show no ad, the next one does, then the count starts again. Counted per
     * placement. `Clicks(0)` shows an ad on every click.
     * ```
     * Clicks(3): click 1, 2, 3 → no ad · click 4 → ad · click 5, 6, 7 → no ad · click 8 → ad · …
     * ```
     */
    data class Clicks(val clicks: Long) : InterstitialInterval
}

/**
 * When the "Loading ad…" dialog (`res/layout/adkit_dialog_loading.xml`, restyle it by adding a layout with the same
 * name to the app) shows before a full-screen ad. Once shown, it stays at least 0.8 s.
 */
enum class LoadingDialog {
    /** Never: a preloaded ad shows at once, otherwise the ad loads behind the current screen. */
    NONE,

    /** Only while an ad has to be loaded; a preloaded ad shows at once. */
    WHILE_LOADING,

    /** Always, also before a preloaded ad, so the user knows an ad is coming. */
    ALWAYS,
}
