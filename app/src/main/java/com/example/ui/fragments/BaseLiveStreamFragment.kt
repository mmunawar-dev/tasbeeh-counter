package com.example.ui.fragments

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.annotation.StringRes
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.example.R
import com.example.analytics.AppAnalytics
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
    protected abstract val youtubeChannelId: String
    protected abstract val isMakkah: Boolean

    private var customFullscreenView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Header
        binding.btnLiveBack.setOnClickListener {
            findNavController().navigateUp()
        }
        binding.tvLiveTitle.text = getString(streamTitleRes)
        binding.tvLiveArabicTitle.text = getString(streamArabicTitleRes)

        // Fallback card content (shown only if WebView fails to load, e.g. offline)
        binding.tvLiveSiteEmoji.text = if (isMakkah) "🕋" else "🕌"
        binding.ivLiveSiteBg.setImageResource(
            if (isMakkah) R.drawable.makkah else R.drawable.madinah
        )
        binding.tvLiveStreamStatus.text = getString(
            R.string.streaming_live_from_format,
            getString(locationNameRes)
        )
        binding.liveFallbackContainer.setOnClickListener { openYoutube() }

        // Info card
        binding.tvLiveLocation.text = getString(locationNameRes)
        binding.tvLiveChannel.text = getString(channelNameRes)
        binding.tvLiveDesc.text = getString(streamDescRes)

        // Open on YouTube — row in info card
        binding.btnLiveOpenYoutubeRow.setOnClickListener { openYoutube() }

        setupYoutubePlayer()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupYoutubePlayer() {
        val webView = binding.webViewLivePlayer
        webView.setBackgroundColor(android.graphics.Color.BLACK)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            useWideViewPort = true
            loadWithOverviewMode = true
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view == null) return
                if (customFullscreenView != null) {
                    callback?.onCustomViewHidden()
                    return
                }
                val decorView = activity?.window?.decorView as? FrameLayout ?: return
                customFullscreenView = view
                customViewCallback = callback
                decorView.addView(
                    view,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
            }

            override fun onHideCustomView() {
                val view = customFullscreenView ?: return
                val decorView = activity?.window?.decorView as? FrameLayout
                decorView?.removeView(view)
                customFullscreenView = null
                customViewCallback?.onCustomViewHidden()
                customViewCallback = null
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                if (isBindingAvailable) {
                    binding.liveFallbackContainer.visibility = View.GONE
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true && isBindingAvailable) {
                    binding.liveFallbackContainer.visibility = View.VISIBLE
                }
            }
        }

        val origin = "https://${requireContext().packageName}"
        val embedUrl = "https://www.youtube.com/embed/live_stream" +
            "?channel=$youtubeChannelId" +
            "&autoplay=1&playsinline=1&enablejsapi=1&rel=0" +
            "&origin=${Uri.encode(origin)}"

        val html = """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
              <style>
                html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000; overflow: hidden; }
                iframe { width: 100%; height: 100%; border: 0; }
              </style>
            </head>
            <body>
              <iframe id="ytplayer"
                src="$embedUrl"
                allow="autoplay; encrypted-media; picture-in-picture; fullscreen"
                allowfullscreen>
              </iframe>
            </body>
            </html>
        """.trimIndent()

        webView.loadDataWithBaseURL(origin, html, "text/html", "utf-8", null)
    }

    override fun onResume() {
        super.onResume()
        if (isBindingAvailable) {
            binding.webViewLivePlayer.onResume()
        }
    }

    override fun onPause() {
        // Strictly pause YouTube playback when leaving foreground (Play Store / YouTube policy compliance)
        pauseYoutubePlayer()
        if (isBindingAvailable) {
            binding.webViewLivePlayer.onPause()
        }
        super.onPause()
    }

    override fun onStop() {
        pauseYoutubePlayer()
        super.onStop()
    }

    override fun onDestroyView() {
        val decorView = activity?.window?.decorView as? FrameLayout
        customFullscreenView?.let { decorView?.removeView(it) }
        customFullscreenView = null
        customViewCallback = null

        if (isBindingAvailable) {
            binding.webViewLivePlayer.apply {
                stopLoading()
                loadUrl("about:blank")
                (parent as? ViewGroup)?.removeView(this)
                destroy()
            }
        }
        super.onDestroyView()
    }

    private fun pauseYoutubePlayer() {
        if (isBindingAvailable) {
            binding.webViewLivePlayer.evaluateJavascript(
                "try { var f = document.getElementById('ytplayer'); if (f && f.contentWindow) { f.contentWindow.postMessage('{\"event\":\"command\",\"func\":\"pauseVideo\",\"args\":\"\"}', '*'); } } catch (e) {}",
                null
            )
        }
    }

    private fun openYoutube() {
        AppAnalytics.logClick(requireContext(), if (isMakkah) "live_makkah_youtube" else "live_madinah_youtube")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(youtubeUrl))
        startActivity(intent)
    }
}
