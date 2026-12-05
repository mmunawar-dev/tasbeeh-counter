package com.example.ui.activities

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.adkit.AdKit
import com.adkit.attach
import com.adkit.slot.SlotHandle
import com.adkit.slot.SlotState
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import com.example.ads.AdRemoteConfig
import com.example.ads.Placements
import com.example.analytics.AppAnalytics
import com.example.databinding.FragmentSplashBinding
import com.example.service.MyPreferences
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SplashActivity : AppCompatActivity() {

  private lateinit var binding: FragmentSplashBinding
  private var hasNavigated = false
  private var hasTriggeredFullScreenAd = false
  private var nativeTimeoutJob: Job? = null
  private var nativeSlotHandle: SlotHandle? = null

  companion object {
    private const val OFFLINE_OR_PREMIUM_DELAY_MS = 2_500L
    private const val REMOTE_CONFIG_TIMEOUT_MS = 3_000L
    private const val NATIVE_WAIT_TIMEOUT_MS = 6_000L
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    applyTheme()
    applySavedLanguage()
    super.onCreate(savedInstanceState)
    binding = FragmentSplashBinding.inflate(layoutInflater)
    enableEdgeToEdge()
    setContentView(binding.root)

    ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
      val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
      view.updatePadding(
        left = systemBars.left,
        top = systemBars.top,
        right = systemBars.right,
        bottom = systemBars.bottom
      )
      insets
    }

    // Apply color span: "Tasbeeh" (the word after "& ") gets the primary green color
    applyAppNameSpan()

    // Animate splash content in
    binding.splashContentContainer.alpha = 0f
    binding.splashContentContainer.scaleX = 0.92f
    binding.splashContentContainer.scaleY = 0.92f
    binding.splashContentContainer.animate()
      .alpha(1f)
      .scaleX(1f)
      .scaleY(1f)
      .setDuration(600)
      .start()

    startSplashFlow()
  }

  override fun onResume() {
    super.onResume()
    AppAnalytics.logScreenResume(this, "splash")
  }

  private fun startSplashFlow() {
    // Variant 2: No internet OR premium user -> wait 2.5s with circular loader and navigate
    if (!isNetworkAvailable() || AdKit.config.isAdFree()) {
      scheduleSimpleNavigation()
      return
    }

    // In DEBUG builds, reset stored consent so the form always shows for testing.
    // Remove this block before releasing to production.
    if (BuildConfig.DEBUG) {
      AdKit.consent.resetForTesting(this)
    }

    // Variant 1: Online & non-premium
    // Remote Config fetch already started in MyApplication.onCreate(); run UMP consent in parallel.
    AdKit.consent.gatherOnLaunch(this) {
      lifecycleScope.launch {
        AdKit.awaitFlags(REMOTE_CONFIG_TIMEOUT_MS)

        if (AdKit.config.isAdFree() || !isNetworkAvailable()) {
          scheduleSimpleNavigation()
          return@launch
        }

        val useInter = AdKit.config.flags.bool(AdRemoteConfig.IS_SPLASH_INTER, false)

        // Preload App Open (or Interstitial) in parallel while the native ad loads & renders
//        if (useInter) {
//          AdKit.interstitials.preload(Placements.splashInter)
//        } else {
//          AdKit.appOpen.preload(Placements.splashAppOpen)
//        }

        // Load top Native Medium ad; trigger preloaded App Open / Interstitial once it gets an impression
        nativeSlotHandle = binding.adSlotSplashNative.attach(this@SplashActivity, Placements.splashNative) { state ->
          when (state) {
            is SlotState.Seen -> {
              nativeTimeoutJob?.cancel()
              triggerFullScreenAd(useInter)
            }
            is SlotState.Unavailable -> {
              nativeTimeoutJob?.cancel()
              triggerFullScreenAd(useInter)
            }
            else -> Unit
          }
        }

        // Safety timeout so splash never hangs if native ad takes too long
        nativeTimeoutJob = launch {
          delay(NATIVE_WAIT_TIMEOUT_MS)
          triggerFullScreenAd(useInter)
        }
      }
    }
  }

  private fun scheduleSimpleNavigation() {
    lifecycleScope.launch {
      delay(OFFLINE_OR_PREMIUM_DELAY_MS)
      navigateOnce()
    }
  }

  private fun triggerFullScreenAd(useInter: Boolean) {
    if (hasTriggeredFullScreenAd || hasNavigated || isFinishing || isDestroyed) return
    hasTriggeredFullScreenAd = true

    if (useInter) {
      AdKit.interstitials.show(this, Placements.splashInter,{
        hideNativeAd()
      }) {
        binding.adSlotSplashNative.visibility = View.VISIBLE

        navigateOnce()
      }
    } else {
      AdKit.appOpen.showOnSplash(this, Placements.splashAppOpen, isShowing = {
        hideNativeAd()
      }) {
        binding.adSlotSplashNative.visibility = View.VISIBLE
        navigateOnce()
      }
    }
  }

  private fun hideNativeAd() {
    binding.adSlotSplashNative.visibility = View.GONE
  }

  private fun navigateOnce() {
    if (hasNavigated || isFinishing || isDestroyed) return
    // Do NOT navigate while the consent form is still on screen – it would be destroyed mid-answer
    if (AdKit.consent.isFormShowing) {
      binding.root.postDelayed(::navigateOnce, 500)
      return
    }
    hasNavigated = true
    navigateToNextScreen()
  }

  private fun isNetworkAvailable(): Boolean {
    val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
      caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
  }

  /**
   * Colors the Tasbeeh word (everything after "& " or "و " separator) with the
   * app primary green, keeping "Prayer Times" in the default text color.
   * Falls back gracefully if no separator is found.
   */
  private fun applyAppNameSpan() {
    val fullName = getString(R.string.app_name)
    val primaryColor = ContextCompat.getColor(this, R.color.sk_primary)

    // Find the split point: last occurrence of "& " covers all locales
    // (English "& ", Arabic "و ", etc. all use &amp; in XML → "& " at runtime)
    val separatorIndex = fullName.lastIndexOf("& ")
    val spanStart = if (separatorIndex >= 0) separatorIndex + 2 else -1

    val spannable = SpannableString(fullName)
    if (spanStart > 0 && spanStart < fullName.length) {
      spannable.setSpan(
        ForegroundColorSpan(primaryColor),
        spanStart,
        fullName.length,
        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
      )
    }
    binding.tvSplashAppName.text = spannable
  }

  private fun navigateToNextScreen() {
    val prefs = getSharedPreferences("sakinah_prefs", Context.MODE_PRIVATE)
    val isOnboarded = prefs.getBoolean("onboarding_completed", false)
    val nextIntent = if (isOnboarded) {
      Intent(this, MainActivity::class.java)
    } else {
      Intent(this, OnboardingActivity::class.java)
    }
    startActivity(nextIntent)
    finish()
  }

  override fun onDestroy() {
    nativeTimeoutJob?.cancel()
    nativeTimeoutJob = null
    binding.adSlotSplashNative.destroy()
    AdKit.fullScreenListener = null
    super.onDestroy()
  }

  private fun applyTheme() {
    val isDark = MyPreferences.isDarkTheme(this)
    val mode = if (isDark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
    AppCompatDelegate.setDefaultNightMode(mode)
  }

  private fun applySavedLanguage() {
    val savedLang = MyPreferences.getSavedLanguage(this)
    val currentLocales = AppCompatDelegate.getApplicationLocales()
    if (currentLocales.isEmpty || currentLocales.toLanguageTags() != savedLang.code) {
      AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(savedLang.code))
    }
  }
}
