package com.example.ui.fragments

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.annotation.StringRes
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.example.R
import com.example.databinding.FragmentLiveStreamBinding
import com.example.viewmodel.SakinahViewModel

abstract class BaseLiveStreamFragment : BaseFragment<FragmentLiveStreamBinding>(FragmentLiveStreamBinding::inflate) {

    protected val viewModel: SakinahViewModel by activityViewModels()

    // Each subclass provides string resource IDs instead of raw strings,
    // so the system resolves them in the active locale automatically.
    @get:StringRes protected abstract val streamTitleRes: Int
    @get:StringRes protected abstract val streamArabicTitleRes: Int
    @get:StringRes protected abstract val locationNameRes: Int
    @get:StringRes protected abstract val channelNameRes: Int
    @get:StringRes protected abstract val streamDescRes: Int
    protected abstract val youtubeUrl: String
    protected abstract val isMakkah: Boolean

    private var isPlaying = true

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Header
        binding.btnLiveBack.setOnClickListener {
            findNavController().navigateUp()
        }
        binding.tvLiveTitle.text = getString(streamTitleRes)
        binding.tvLiveArabicTitle.text = getString(streamArabicTitleRes)

        // Player card
        binding.tvLiveSiteEmoji.text = if (isMakkah) "🕋" else "🕌"
        binding.ivLiveSiteBg.setImageResource(
            if (isMakkah) R.drawable.makkah else R.drawable.madinah
        )
        binding.tvLiveStreamStatus.text = getString(
            R.string.streaming_live_from_format,
            getString(locationNameRes)
        )

        // Info card
        binding.tvLiveLocation.text = getString(locationNameRes)
        binding.tvLiveChannel.text = getString(channelNameRes)
        binding.tvLiveDesc.text = getString(streamDescRes)

        // Open on YouTube — row in info card
        binding.btnLiveOpenYoutubeRow.setOnClickListener { openYoutube() }
    }

    private fun openYoutube() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(youtubeUrl))
        startActivity(intent)
    }
}
