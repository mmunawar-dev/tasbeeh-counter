package com.example.ui.fragments

import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import com.adkit.attach
import com.example.ads.Placements
import com.example.databinding.FragmentLanguageSelectBinding
import com.example.ui.adapters.LanguageAdapter
import com.example.viewmodel.SakinahViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class LanguageSelectFragment : BaseFragment<FragmentLanguageSelectBinding>(FragmentLanguageSelectBinding::inflate) {

  private val viewModel: SakinahViewModel by activityViewModels()
  private var languageAdapter: LanguageAdapter? = null

  override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
    super.onViewCreated(view, savedInstanceState)

    binding.btnLanguageBack.visibility = View.VISIBLE
    binding.btnLanguageBack.setOnClickListener {
      findNavController().navigateUp()
    }

    val currentLang = currentlyActiveLanguage()
    if (viewModel.uiState.value.selectedLanguage != currentLang) {
      viewModel.selectLanguage(currentLang)
    }
    var pendingLanguage = currentLang

    languageAdapter = LanguageAdapter(pendingLanguage) { selected ->
      pendingLanguage = selected
      languageAdapter?.updateSelectedLanguage(selected)
    }

    binding.rvLanguages.layoutManager = GridLayoutManager(requireContext(), 2)
    binding.rvLanguages.adapter = languageAdapter
    binding.adSlotLanguage.attach(viewLifecycleOwner, Placements.languageBanner)

    binding.btnLanguageApply.setOnClickListener {
      Log.d("LanguageActivity_screen", "onViewCreated: language :${pendingLanguage.nativeName}")
      viewModel.selectLanguage(pendingLanguage)
      com.example.service.SakinahPreferences.saveLanguage(requireContext(), pendingLanguage)
      val appLocale = androidx.core.os.LocaleListCompat.forLanguageTags(pendingLanguage.code)
      androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(appLocale)
      findNavController().navigateUp()
    }
  }

  private fun currentlyActiveLanguage(): com.example.model.AppLanguage {
    val appCompatLocales = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales()
    if (!appCompatLocales.isEmpty) {
      val activeTag = appCompatLocales.toLanguageTags()
      val match = com.example.model.AppLanguage.entries.firstOrNull { lang ->
        activeTag == lang.code ||
          activeTag.startsWith(lang.code + "-") ||
          activeTag.startsWith(lang.code + "_")
      }
      if (match != null) {
        com.example.service.SakinahPreferences.saveLanguage(requireContext(), match)
        return match
      }
    }
    return com.example.service.SakinahPreferences.getSavedLanguage(requireContext())
  }
}
