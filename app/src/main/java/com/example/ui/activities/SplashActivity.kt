package com.example.ui.activities

import android.animation.ObjectAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.animation.DecelerateInterpolator
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.databinding.FragmentSplashBinding

import androidx.appcompat.app.AppCompatDelegate
import com.example.service.SakinahPreferences

import androidx.core.os.LocaleListCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.adkit.AdKit
import com.example.ads.AdRemoteConfig
import com.example.ads.Placements
import kotlinx.coroutines.launch

class SplashActivity : AppCompatActivity() {

  private lateinit var binding: FragmentSplashBinding
  private var progressAnimator: ObjectAnimator? = null
  private var hasNavigated = false
  private var isAnimationFinished = false
  private var isAdFlowFinished = false

  companion object {
    private const val SPLASH_DURATION_MS = 3500L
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
        top = 0,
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

    // Animate progress bar from 0 → 100
    binding.progressBar.progress = 0
    progressAnimator = ObjectAnimator.ofInt(binding.progressBar, "progress", 0, 100).apply {
      duration = SPLASH_DURATION_MS
      interpolator = DecelerateInterpolator()
      addListener(object : android.animation.AnimatorListenerAdapter() {
        override fun onAnimationEnd(animation: android.animation.Animator) {
          isAnimationFinished = true
          tryNavigateToNextScreen()
        }
      })
      start()
    }

    // Gather UMP consent, await Remote Config flags, then show splash App Open (or Interstitial if configured)
    AdKit.consent.gatherOnLaunch(this) {
      lifecycleScope.launch {
        AdKit.awaitFlags(3_000)
        val useInter = AdKit.config.flags.bool(AdRemoteConfig.IS_SPLASH_INTER, false)
        if (useInter) {
          AdKit.interstitials.show(this@SplashActivity, Placements.splashInter) {
            isAdFlowFinished = true
            tryNavigateToNextScreen()
          }
        } else {
          AdKit.appOpen.showOnSplash(this@SplashActivity, Placements.splashAppOpen) {
            isAdFlowFinished = true
            tryNavigateToNextScreen()
          }
        }
      }
    }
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

  private fun tryNavigateToNextScreen() {
    if (hasNavigated || !isAnimationFinished || !isAdFlowFinished) return
    hasNavigated = true
    navigateToNextScreen()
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
    super.onDestroy()
    progressAnimator?.cancel()
    progressAnimator = null
  }

  private fun applyTheme() {
    val isDark = SakinahPreferences.isDarkTheme(this)
    val mode = if (isDark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
    AppCompatDelegate.setDefaultNightMode(mode)
  }

  private fun applySavedLanguage() {
    val savedLang = SakinahPreferences.getSavedLanguage(this)
    val currentLocales = AppCompatDelegate.getApplicationLocales()
    if (currentLocales.isEmpty || currentLocales.toLanguageTags() != savedLang.code) {
      AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(savedLang.code))
    }
  }
}
