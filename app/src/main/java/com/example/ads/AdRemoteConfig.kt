package com.example.ads

/**
 * Central registry of **every** Firebase Remote Config key used by the ads layer.
 *
 * Key-naming convention (matches the keys in `remote_config_defaults.xml` and the
 * exported `remote_config.json`):
 *
 * | suffix          | type    | meaning                                             |
 * |-----------------|---------|-----------------------------------------------------|
 * | `_banner_id`    | String  | AdMob banner ad-unit id                             |
 * | `_native_id`    | String  | AdMob native ad-unit id                             |
 * | `_id`           | String  | Full-screen (inter / app open) ad-unit id           |
 * | `_format`       | Long    | AdFormat code (0 = off, 1–6 banner, 7–9 native, 10) |
 * | `_ad_type`      | Long    | Which family is enabled: 1 = banner, 2 = native     |
 * | `_enabled`      | Boolean | Full-screen placement on/off                        |
 * | `_interval`     | Long    | Interstitial click counter or time interval          |
 * | `_cooldown_seconds` | Long | App-open cooldown after the last full-screen ad     |
 * | `is_splash_inter`   | Boolean | true → splash loads interstitial; false → app open |
 * | `inter_click_counter`   | Long | Global interstitial click counter value         |
 * | `inter_time_interval`   | Long | Global interstitial time interval (seconds)    |
 */
object AdRemoteConfig {

    // ── Shared / global ad-unit ids ──────────────────────────────────────────
    const val ADMOB_BANNER_ID         = "admob_banner_id"
    const val ADMOB_NATIVE_ID         = "admob_native_id"
    const val ADMOB_INTERSTITIAL_ID   = "admob_interstitial_id"
    const val ADMOB_APP_OPEN_ID       = "admob_app_open_id"

    // ── Onboarding banner ────────────────────────────────────────────────────
    const val ONBOARDING_BANNER_ID     = "onboarding_banner_banner_id"
    const val ONBOARDING_BANNER_FORMAT = "onboarding_banner_format"
    const val ONBOARDING_BANNER_AD_TYPE = "onboarding_banner_ad_type"

    // ── Language banner ──────────────────────────────────────────────────────
    const val LANGUAGE_BANNER_ID       = "language_banner_banner_id"
    const val LANGUAGE_BANNER_FORMAT   = "language_banner_format"
    const val LANGUAGE_BANNER_AD_TYPE  = "language_banner_ad_type"

    // ── Dashboard banner ─────────────────────────────────────────────────────
    const val DASHBOARD_BANNER_ID      = "dashboard_banner_banner_id"
    const val DASHBOARD_BANNER_FORMAT  = "dashboard_banner_format"
    const val DASHBOARD_BANNER_AD_TYPE = "dashboard_banner_ad_type"

    // ── Prayer times banner ──────────────────────────────────────────────────
    const val PRAYER_TIMES_BANNER_ID     = "prayer_times_banner_banner_id"
    const val PRAYER_TIMES_BANNER_FORMAT = "prayer_times_banner_format"
    const val PRAYER_TIMES_BANNER_AD_TYPE = "prayer_times_banner_ad_type"

    // ── Qibla direction banner ───────────────────────────────────────────────
    const val QIBLA_DIRECTION_BANNER_ID     = "qibla_direction_banner_banner_id"
    const val QIBLA_DIRECTION_BANNER_FORMAT = "qibla_direction_banner_format"
    const val QIBLA_DIRECTION_BANNER_AD_TYPE = "qibla_direction_banner_ad_type"

    // ── Dua banner ───────────────────────────────────────────────────────────
    const val DUA_BANNER_ID     = "dua_banner_banner_id"
    const val DUA_BANNER_FORMAT = "dua_banner_format"
    const val DUA_BANNER_AD_TYPE = "dua_banner_ad_type"

    // ── Dashboard native ─────────────────────────────────────────────────────
    const val DASHBOARD_NATIVE_ID     = "dashboard_native_native_id"
    const val DASHBOARD_NATIVE_FORMAT = "dashboard_native_format"
    const val DASHBOARD_NATIVE_AD_TYPE = "dashboard_native_ad_type"

    // ── Splash native ────────────────────────────────────────────────────────
    const val SPLASH_NATIVE_ID     = "splash_native_native_id"
    const val SPLASH_NATIVE_FORMAT = "splash_native_format"
    const val SPLASH_NATIVE_AD_TYPE = "splash_native_ad_type"

    // ── Onboarding native ────────────────────────────────────────────────────
    const val ONBOARDING_NATIVE_ID     = "onboarding_native_native_id"
    const val ONBOARDING_NATIVE_FORMAT = "onboarding_native_format"
    const val ONBOARDING_NATIVE_AD_TYPE = "onboarding_native_ad_type"

    // ── Splash interstitial ──────────────────────────────────────────────────
    const val SPLASH_INTER_AD_ID   = "splash_inter_id"
    const val SPLASH_INTER_ENABLED = "splash_inter_enabled"
    const val SPLASH_INTER_INTERVAL = "splash_inter_interval"

    // ── Main interstitial ────────────────────────────────────────────────────
    const val MAIN_INTER_AD_ID   = "main_inter_id"
    const val MAIN_INTER_ENABLED = "main_inter_enabled"
    const val MAIN_INTER_INTERVAL = "main_inter_interval"

    // ── Splash app-open ──────────────────────────────────────────────────────
    const val SPLASH_APPOPEN_AD_ID       = "splash_app_open_id"
    const val SPLASH_APPOPEN_ENABLED     = "splash_app_open_enabled"
    const val SPLASH_APPOPEN_COOLDOWN    = "splash_app_open_cooldown_seconds"

    // ── Splash ad-type toggle ────────────────────────────────────────────────
    /** true → splash loads interstitial ad; false → splash loads app-open ad */
    const val IS_SPLASH_INTER = "is_splash_inter"

    // ── Global interstitial controls ─────────────────────────────────────────
    const val INTER_CLICK_COUNTER  = "inter_click_counter"
    const val INTER_TIME_INTERVAL  = "inter_time_interval"

    // ── Global enable flags ──────────────────────────────────────────────────
    const val IS_INTER_ENABLE = "is_inter_enable"
}
