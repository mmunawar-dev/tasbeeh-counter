package com.adkit.internal

import android.app.Activity
import android.os.Build
import com.adkit.AdFormat
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize

internal object BannerSizing {

    /**
     * The [AdSize] for a banner [format] in a slot [widthDp] wide. SDK 1.6 marks the regular anchored adaptive size
     * deprecated in favour of the large one; code 1 keeps it on purpose (code 4 is the large one).
     */
    @Suppress("DEPRECATION")
    fun adSize(activity: Activity, format: AdFormat, widthDp: Int, maxHeightDp: Int): AdSize = when (format) {
        AdFormat.BANNER_INLINE_FIXED ->
            AdSize.getInlineAdaptiveBannerAdSize(widthDp, maxHeightDp.coerceAtLeast(MIN_INLINE_HEIGHT_DP))

        AdFormat.BANNER_INLINE_ADAPTIVE ->
            AdSize.getCurrentOrientationInlineAdaptiveBannerAdSize(activity, widthDp)

        AdFormat.BANNER_LARGE_ANCHORED ->
            AdSize.getLargeAnchoredAdaptiveBannerAdSize(activity, widthDp)

        AdFormat.BANNER_MEDIUM_RECTANGLE -> AdSize.MEDIUM_RECTANGLE

        // Anchored and collapsible banners
        else -> AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity, widthDp)
    }

    /** Height the shimmer reserves while a banner of [format] loads, close to the ad's own. */
    fun placeholderHeightDp(format: AdFormat, maxHeightDp: Int): Int = when (format) {
        AdFormat.BANNER_INLINE_FIXED -> maxHeightDp.coerceIn(MIN_INLINE_HEIGHT_DP, 100)
        AdFormat.BANNER_INLINE_ADAPTIVE -> 100
        AdFormat.BANNER_LARGE_ANCHORED -> 90
        AdFormat.BANNER_MEDIUM_RECTANGLE -> 250
        else -> 56
    }

    @Suppress("DEPRECATION")
    fun windowWidthPx(activity: Activity): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.windowManager.currentWindowMetrics.bounds.width()
        } else {
            activity.resources.displayMetrics.widthPixels
        }

    private const val MIN_INLINE_HEIGHT_DP = 50
}
