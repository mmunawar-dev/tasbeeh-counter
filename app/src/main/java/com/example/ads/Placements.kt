package com.example.ads

import com.adkit.placement.AdPlacement
import com.adkit.placement.InterstitialInterval
import com.adkit.placement.LoadingDialog
import com.adkit.placement.ReloadPolicy

/**
 * Every ad placement in the app, declared once.
 *
 * The Remote Config keys are built from the placement key automatically:
 *   • Inline  → `<key>_format`, `<key>_banner_id`, `<key>_native_id`
 *   • Full-screen → `<key>_enabled`, `<key>_id`, `<key>_interval` / `<key>_cooldown_seconds`
 *
 * See the ad units file for the matching Remote Config values.
 */
object Placements {

    // ── Inline (banner / native) ──────────────────────────────────────────────

    /** Onboarding screen – inline adaptive banner at the bottom of the Next button */
    val onboardingBanner = AdPlacement.Inline("onboarding_banner")

    /** Language selection screen – inline adaptive banner below the RecyclerView */
    val languageBanner = AdPlacement.Inline("language_banner")

    /** Dashboard / home – inline adaptive banner before "Daily Worship Utilities" */
    val dashboardBanner = AdPlacement.Inline("dashboard_banner", reload = ReloadPolicy.ReuseShownAd)

    /** Prayer times screen – inline adaptive banner at the bottom */
    val prayerTimesBanner = AdPlacement.Inline("prayer_times_banner")

    /** Qibla direction screen – collapsible banner at the bottom */
    val qiblaDirectionBanner = AdPlacement.Inline("qibla_direction_banner", reload = ReloadPolicy.ReuseShownAd)

    /** Dua screen – inline fixed banner after 2 items */
    val duaBanner = AdPlacement.Inline("dua_banner", reload = ReloadPolicy.ReuseShownAd)

    /** Dashboard – medium native before "Daily Worship Utilities" */
    val dashboardNative = AdPlacement.Inline("dashboard_native")

    /** Splash / loading screen – medium native at the top */
    val splashNative = AdPlacement.Inline("splash_native")

    /** Onboarding screen – native at the bottom of the Next button */
    val onboardingNative = AdPlacement.Inline("onboarding_native")

    // ── Interstitial ──────────────────────────────────────────────────────────

    /** Splash interstitial (shown if isSplashInter = true) */
    val splashInter = AdPlacement.Interstitial(
        key = "splash_inter",
        interval = InterstitialInterval.Time(0),
        loadingDialog = LoadingDialog.NONE,
    )

    /** Main/home screen – shown on feature-button clicks */
    val mainInter = AdPlacement.Interstitial(
        key = "main_inter",
        interval = InterstitialInterval.Clicks(3), loadingDialog = LoadingDialog.ALWAYS
    )

    // ── App Open ──────────────────────────────────────────────────────────────

    /** Splash app-open ad (shown if isSplashInter = false) */
    val splashAppOpen = AdPlacement.AppOpen("splash_app_open")
}
