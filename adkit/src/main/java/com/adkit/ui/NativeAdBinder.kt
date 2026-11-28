package com.adkit.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import com.adkit.AdFormat
import com.adkit.R
import com.google.android.libraries.ads.mobile.sdk.nativead.MediaView
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdView

/**
 * Inflates the native layout of a format and binds a [NativeAd] to it.
 *
 * Layouts: `adkit_native_small`, `adkit_native_medium`, `adkit_native_large`. An app can restyle them by adding a
 * layout with the same name, keeping the ids (`adkit_headline`, `adkit_body`, `adkit_cta`, `adkit_icon`,
 * `adkit_media`, `adkit_advertiser`, `adkit_badge`). Keep the "Ad" badge and the headline visible (AdMob policy).
 */
internal object NativeAdBinder {

    fun inflate(parent: ViewGroup, format: AdFormat): NativeAdView {
        val layout = when (format) {
            AdFormat.NATIVE_SMALL -> R.layout.adkit_native_small
            AdFormat.NATIVE_LARGE -> R.layout.adkit_native_large
            else -> R.layout.adkit_native_medium
        }
        return LayoutInflater.from(parent.context).inflate(layout, parent, false) as NativeAdView
    }

    fun bind(view: NativeAdView, ad: NativeAd) {
        view.findViewById<TextView>(R.id.adkit_headline)?.let {
            it.text = ad.headline
            view.headlineView = it
        }

        view.findViewById<TextView>(R.id.adkit_body)?.let {
            it.text = ad.body
            it.visibility = if (ad.body.isNullOrBlank()) View.INVISIBLE else View.VISIBLE
            view.bodyView = it
        }

        view.findViewById<TextView>(R.id.adkit_cta)?.let {
            it.text = ad.callToAction
            it.visibility = if (ad.callToAction.isNullOrBlank()) View.INVISIBLE else View.VISIBLE
            view.callToActionView = it
        }

        view.findViewById<ImageView>(R.id.adkit_icon)?.let {
            val icon = ad.icon?.drawable
            it.setImageDrawable(icon)
            it.visibility = if (icon == null) View.GONE else View.VISIBLE
            view.iconView = it
        }

        view.findViewById<TextView>(R.id.adkit_advertiser)?.let {
            it.text = ad.advertiser
            it.visibility = if (ad.advertiser.isNullOrBlank()) View.INVISIBLE else View.VISIBLE
            view.advertiserView = it
        }

        val media = view.findViewById<MediaView>(R.id.adkit_media)
        media?.mediaContent = ad.mediaContent

        // After every asset view is set
        view.registerNativeAd(ad, media)
    }
}
