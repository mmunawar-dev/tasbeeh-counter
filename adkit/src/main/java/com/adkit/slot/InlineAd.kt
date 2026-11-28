package com.adkit.slot

import android.app.Activity
import android.content.MutableContextWrapper
import com.adkit.AdFormat
import com.adkit.internal.detachFromParent
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import java.lang.ref.WeakReference

/**
 * What an inline request asks for. Banners carry the slot width they were sized for (and the max height of an inline
 * fixed banner); natives carry 0.
 */
internal data class Spec(
    val format: AdFormat,
    val unitId: String,
    val widthDp: Int,
    val maxHeightDp: Int,
) {
    /** Same ad request except for the width: an ad of the other orientation. */
    fun sameExceptWidth(other: Spec) = copy(widthDp = other.widthDp) == other
}

/** A loaded banner or native ad, kept in the slot cache. Main thread only. */
internal sealed class InlineAd(val spec: Spec, val placementKey: String) {
    var impressed = false
    var impressionAtMs = 0L
    var destroyed = false
        private set

    fun destroy() {
        if (destroyed) return
        destroyed = true
        release()
    }

    protected abstract fun release()

    /**
     * A banner and the [AdView] it was loaded into (`AdView.loadAd`). The view moves from slot to slot with the ad.
     * Its context is a [MutableContextWrapper]: it points at the activity showing it, and at the application while
     * the ad waits in the cache, so a cached banner never holds a closed screen.
     */
    class Banner(val ad: BannerAd, val adView: AdView, spec: Spec, placementKey: String) : InlineAd(spec, placementKey) {
        /** The activity the ad was last registered with (`registerBannerAd`). */
        var registeredWith: WeakReference<Activity>? = null

        fun hostIn(activity: Activity) {
            (adView.context as? MutableContextWrapper)?.baseContext = activity
        }

        fun park() {
            (adView.context as? MutableContextWrapper)?.let { it.baseContext = it.applicationContext }
        }

        override fun release() {
            adView.detachFromParent()
            runCatching { adView.destroy() }
            ad.destroy()
        }
    }

    class Native(val ad: NativeAd, spec: Spec, placementKey: String) : InlineAd(spec, placementKey) {
        override fun release() = ad.destroy()
    }

    override fun toString() = "${spec.format}@${spec.widthDp}dp"
}
