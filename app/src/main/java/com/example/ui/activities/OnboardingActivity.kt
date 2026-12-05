package com.example.ui.activities

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.WindowInsets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.viewpager2.widget.ViewPager2
import com.adkit.attach
import com.example.MainActivity
import com.example.R
import com.example.ads.Placements
import com.example.analytics.AppAnalytics
import com.example.databinding.FragmentOnboardingBinding
import com.example.ui.adapters.OnboardingAdapter

class OnboardingActivity : AppCompatActivity() {

  private lateinit var binding: FragmentOnboardingBinding

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    binding = FragmentOnboardingBinding.inflate(layoutInflater)
    setContentView(binding.root)
    WindowCompat.setDecorFitsSystemWindows(window, false)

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
    val adapter = OnboardingAdapter()
    binding.vpOnboarding.adapter = adapter
    binding.adSlotOnboarding.attach(this, Placements.onboardingBanner)

    binding.vpOnboarding.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
      override fun onPageSelected(position: Int) {
        super.onPageSelected(position)
        updateDots(position)
        if (position == adapter.pages.lastIndex) {
          binding.tvBtnOnboardingText.text = getString(R.string.get_started)
        } else {
          binding.tvBtnOnboardingText.text = getString(R.string.next)
        }
      }
    })

    binding.btnOnboardingNext.setOnClickListener {
      val current = binding.vpOnboarding.currentItem
      if (current < adapter.pages.lastIndex) {
        AppAnalytics.logClick(this, "onboarding_next")
        binding.vpOnboarding.currentItem = current + 1
      } else {
        AppAnalytics.logClick(this, "onboarding_get_started")
        completeOnboarding()
      }
    }
  }

  override fun onResume() {
    super.onResume()
    AppAnalytics.logScreenResume(this, "onboarding")
  }

  private fun completeOnboarding() {
    val prefs = getSharedPreferences("sakinah_prefs", Context.MODE_PRIVATE)
    prefs.edit().putBoolean("onboarding_completed", true).apply()
    startActivity(Intent(this, MainActivity::class.java))
    finish()
  }

  private fun updateDots(activeIndex: Int) {
    val dots = listOf(binding.dot0, binding.dot1, binding.dot2)
    val density = resources.displayMetrics.density

    dots.forEachIndexed { index, dot ->
      if (index == activeIndex) {
        dot.setBackgroundResource(R.drawable.bg_dot_active)
        dot.layoutParams = dot.layoutParams.apply {
          width = (22 * density).toInt()
          height = (6 * density).toInt()
        }
      } else {
        dot.setBackgroundResource(R.drawable.bg_dot_inactive)
        dot.layoutParams = dot.layoutParams.apply {
          width = (6 * density).toInt()
          height = (6 * density).toInt()
        }
      }
    }
  }
}
