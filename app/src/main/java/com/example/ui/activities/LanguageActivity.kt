package com.example.ui.activities

import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.GridLayoutManager
import com.adkit.attach
import com.example.ads.Placements
import com.example.analytics.AppAnalytics
import com.example.databinding.FragmentLanguageSelectBinding
import com.example.model.AppLanguage
import com.example.service.MyPreferences
import com.example.ui.adapters.LanguageAdapter

class LanguageActivity : AppCompatActivity() {

  private lateinit var binding: FragmentLanguageSelectBinding
  private var selectedLanguage: AppLanguage = AppLanguage.ENGLISH
  private var languageAdapter: LanguageAdapter? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = FragmentLanguageSelectBinding.inflate(layoutInflater)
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
    binding.btnLanguageBack.visibility = View.VISIBLE
    binding.btnLanguageBack.setOnClickListener {
      finish()
    }

    selectedLanguage = currentlyActiveLanguage()

    languageAdapter = LanguageAdapter(selectedLanguage) { lang ->
      selectedLanguage = lang
      languageAdapter?.updateSelectedLanguage(lang)
    }

    binding.rvLanguages.layoutManager = GridLayoutManager(this, 2)
    binding.rvLanguages.adapter = languageAdapter
    binding.adSlotLanguage.attach(this, Placements.languageBanner)

    binding.btnLanguageApply.setOnClickListener {
      AppAnalytics.logClick(this, "language_apply")
      MyPreferences.saveLanguage(this, selectedLanguage)
      val appLocale = LocaleListCompat.forLanguageTags(selectedLanguage.code)
      AppCompatDelegate.setApplicationLocales(appLocale)
      finish()
    }
  }

  override fun onResume() {
    super.onResume()
    AppAnalytics.logScreenResume(this, "language")
  }

  /**
   * Determines which language is currently active by checking AppCompat's stored locale first
   * (which persists across process restarts), then falling back to MyPreferences.
   * This ensures the adapter always highlights the correct language after app relaunch.
   */
  private fun currentlyActiveLanguage(): AppLanguage {
    val appCompatLocales = AppCompatDelegate.getApplicationLocales()
    if (!appCompatLocales.isEmpty) {
      val activeTag = appCompatLocales.toLanguageTags()
      // AppCompat may return compound tags like "ur-PK"; match on the base language code
      val match = AppLanguage.entries.firstOrNull { lang ->
        activeTag == lang.code ||
          activeTag.startsWith(lang.code + "-") ||
          activeTag.startsWith(lang.code + "_")
      }
      if (match != null) {
        // Keep MyPreferences in sync with AppCompat's authoritative value
        MyPreferences.saveLanguage(this, match)
        return match
      }
    }
    return MyPreferences.getSavedLanguage(this)
  }
}
