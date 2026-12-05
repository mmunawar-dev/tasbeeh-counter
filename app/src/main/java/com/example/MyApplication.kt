package com.example

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.adkit.AdKit
import com.adkit.AdKitConfig
import com.adkit.analytics.FirebaseAdAnalytics
import com.adkit.flags.FirebaseFlagSource
import com.example.service.MyPreferences

class MyApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // Apply saved language (defaults to English) before any Activity is created
        // so the first launch doesn't inherit the device's system locale.
        val savedLang = MyPreferences.getSavedLanguage(this)
        val currentLocales = AppCompatDelegate.getApplicationLocales()
        if (currentLocales.isEmpty || currentLocales.toLanguageTags() != savedLang.code) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(savedLang.code))
        }

        // ── AdKit initialisation ──
        AdKit.init(
            this,
            AdKitConfig(
                appId = getString(R.string.admob_app_id),
                useTestUnits = BuildConfig.DEBUG,
                flags = FirebaseFlagSource(
                    defaultsXml = R.xml.remote_config_defaults,
                    minFetchIntervalSeconds = if (BuildConfig.DEBUG) 0 else 3_600,
                ),
                analytics = FirebaseAdAnalytics(this, enabled = !BuildConfig.DEBUG),
                consentDebugEea = BuildConfig.DEBUG,
                logging = BuildConfig.DEBUG,
            )
        )

        // Show app open ad when the user returns to the foreground
//        AdKit.appOpen.enable(
//            Placements.splashAppOpen,
//            skipOn = setOf(
//                com.example.ui.activities.SplashActivity::class.java,
//            ),
//        )
    }
}
