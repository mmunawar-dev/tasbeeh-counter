package com.example.ui.fragments

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.example.analytics.AppAnalytics
import com.example.databinding.FragmentDuaDetailBinding
import com.example.viewmodel.SakinahViewModel

class DuaDetailFragment : BaseFragment<FragmentDuaDetailBinding>(FragmentDuaDetailBinding::inflate) {

    override val analyticsScreenName: String = "dua_detail"
    private val viewModel: SakinahViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnDuaDetailBack.setOnClickListener {
            findNavController().navigateUp()
        }

        val currentDua = viewModel.uiState.value.selectedDuaItem
        if (currentDua != null) {
            val ctx = requireContext()
            val localizedTitle = currentDua.getTitle(ctx)
            val localizedTrans = currentDua.getTranslation(ctx)
            val localizedBenefit = currentDua.getBenefit(ctx)
            binding.tvDetailDuaTitle.text = localizedTitle
            binding.tvDetailDuaRef.text = currentDua.reference
            binding.tvDetailDuaArabic.text = currentDua.arabic
            binding.tvDetailDuaTransliteration.text = currentDua.transliteration
            binding.tvDetailDuaTranslation.text = "“$localizedTrans”"
            binding.tvDetailDuaBenefit.text = localizedBenefit

            binding.btnDuaDetailShare.setOnClickListener {
                val shareBody = buildString {
                    append(localizedTitle)
                    append("\n\n")
                    append(currentDua.arabic)
                    append("\n\n")
                    append(currentDua.transliteration)
                    append("\n\n\"")
                    append(localizedTrans)
                    append("\"\n\n")
                    append(getString(com.example.R.string.reference_prefix))
                    append(currentDua.reference)
                    if (localizedBenefit.isNotBlank()) {
                        append("\n")
                        append(getString(com.example.R.string.benefit_format, localizedBenefit))
                    }
                }
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, localizedTitle)
                    putExtra(Intent.EXTRA_TEXT, shareBody)
                }
                startActivity(Intent.createChooser(intent, getString(com.example.R.string.share_supplication)))
            }
        } else {
            findNavController().navigateUp()
        }
    }
}
