package com.adkit

import com.adkit.analytics.AdAnalytics
import com.adkit.flags.FlagSource

/**
 * Everything the module needs, given once to [AdKit.init] in `Application.onCreate`.
 *
 * @property appId AdMob app id (`ca-app-pub-…~…`). Also put it in the manifest as
 *   `com.google.android.gms.ads.APPLICATION_ID`.
 * @property useTestUnits every placement uses Google's test ad unit for its format (pass `BuildConfig.DEBUG`).
 * @property flags where placements read their Remote Config keys ([com.adkit.flags.FirebaseFlagSource]).
 * @property isAdFree premium, session premium…: checked before anything else; no consent form and no cached ad.
 * @property analytics where ad events go ([com.adkit.analytics.FirebaseAdAnalytics]).
 * @property testDeviceIds test devices for ads and consent: the hashed ids the SDKs print in Logcat.
 * @property underAgeOfConsent tags consent and ad requests as under the age of consent.
 * @property consentDebugEea debug only: act as if the device were in the EEA, so the consent form shows anywhere.
 * @property loadTimeoutMs how long a full-screen ad may load behind the loading dialog.
 * @property splashTimeoutMs how long the splash app open ad may load.
 * @property logging Logcat logs with the tag "AdKit" (pass `BuildConfig.DEBUG`).
 */
data class AdKitConfig(
    val appId: String,
    val useTestUnits: Boolean,
    val flags: FlagSource,
    val isAdFree: () -> Boolean = { false },
    val analytics: AdAnalytics = AdAnalytics.None,
    val testDeviceIds: List<String> = emptyList(),
    val underAgeOfConsent: Boolean = false,
    val consentDebugEea: Boolean = false,
    val loadTimeoutMs: Long = 7_000,
    val splashTimeoutMs: Long = 12_000,
    val logging: Boolean = false,
)
