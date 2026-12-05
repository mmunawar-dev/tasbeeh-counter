package com.adkit.ui

import android.app.Activity
import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import androidx.annotation.LayoutRes
import com.adkit.AdFormat
import com.adkit.R
import com.adkit.SlotAccepts
import com.adkit.internal.AdLog
import com.adkit.internal.BannerSizing
import com.adkit.internal.detachFromParent
import com.adkit.slot.InlineAd
import com.adkit.slot.SlotBinding
import com.facebook.shimmer.ShimmerFrameLayout
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdView
import java.lang.ref.WeakReference

/**
 * The XML container of an inline ad. It shows whatever the placement's Remote Config `<key>_format` picks: any banner
 * type or a small / medium / large native ([AdFormat]), so one container can switch between banner and native in
 * production. Without a value it shows [AdFormat.DEFAULT_BANNER].
 *
 * Use [BannerSlotView] or [NativeSlotView] for a container that must stay a banner or a native.
 *
 * ```xml
 * <com.adkit.ui.AdSlotView
 *     android:id="@+id/adSlot"
 *     android:layout_width="match_parent"
 *     android:layout_height="wrap_content"
 *     app:adkit_bannerMaxHeight="100dp" />   <!-- optional: max height of an inline fixed banner (code 2) -->
 * ```
 * Then `binding.adSlot.attach(this, Placements.homeTop)` (fragments: `viewLifecycleOwner`).
 *
 * The width must come from the parent (`match_parent` or a fixed size): banners are sized to it. Shimmer while
 * loading, the ad when ready, collapsed (GONE) when there is none. Keep app UI (floating buttons, nav rails) off the
 * slot: nothing may cover an ad.
 */
open class AdSlotView internal constructor(
    context: Context,
    attrs: AttributeSet?,
    defStyleAttr: Int,
    internal val accepts: SlotAccepts,
) : FrameLayout(context, attrs, defStyleAttr) {

    @JvmOverloads
    constructor(context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0) :
        this(context, attrs, defStyleAttr, SlotAccepts.ANY)

    /** Max height of an inline fixed banner (code 2) in this slot, in dp (`app:adkit_bannerMaxHeight`, default 132). */
    var bannerMaxHeightDp: Int = DEFAULT_BANNER_MAX_HEIGHT_DP

    internal var binding: SlotBinding? = null
    internal var lastEntryKey: String? = null

    internal var displayedAd: InlineAd? = null
        private set

    private var shimmer: ShimmerFrameLayout? = null
    private var shimmerFormat: AdFormat? = null
    private var nativeView: NativeAdView? = null

    init {
        clipChildren = false
        clipToPadding = false
        val a = context.obtainStyledAttributes(attrs, R.styleable.AdSlotView, defStyleAttr, 0)
        if (a.hasValue(R.styleable.AdSlotView_adkit_bannerMaxHeight)) {
            val px = a.getDimensionPixelSize(R.styleable.AdSlotView_adkit_bannerMaxHeight, 0)
            bannerMaxHeightDp = (px / resources.displayMetrics.density).toInt()
        }
        a.recycle()

        // Layout editor preview
        if (isInEditMode) showShimmer(accepts.defaultFormat)
    }

    // ---- rendering, called by the module on the main thread ----

    internal fun showShimmer(format: AdFormat) {
        visibility = VISIBLE
        if (shimmer != null && shimmerFormat == format && shimmer?.parent === this) {
            shimmer?.startShimmer()
            return
        }
        clearContent()
        val layout = shimmerLayout(format) ?: return
        val view = LayoutInflater.from(context).inflate(layout, this, false) as ShimmerFrameLayout
        if (format.isBanner) {
            val heightDp = BannerSizing.placeholderHeightDp(format, bannerMaxHeightDp)
            view.findViewById<View>(R.id.adkit_shimmer_block)?.layoutParams?.height =
                (heightDp * resources.displayMetrics.density).toInt()
        }
        addView(view)
        if (!isInEditMode) view.startShimmer()
        shimmer = view
        shimmerFormat = format
    }

    internal fun showAd(ad: InlineAd, activity: Activity) {
        when (ad) {
            is InlineAd.Banner -> showBanner(ad, activity)
            is InlineAd.Native -> showNative(ad)
        }
    }

    private fun showBanner(ad: InlineAd.Banner, activity: Activity) {
        val adView = ad.adView
        if (displayedAd === ad && adView.parent === this) {
            visibility = VISIBLE
            return
        }
        clearContent()
        try {
            ad.hostIn(activity)
            // Registered with each screen that shows it (the first one too, as bitbox did after loadAd)
            if (ad.registeredWith?.get() !== activity) {
                adView.registerBannerAd(ad.ad, activity)
                ad.registeredWith = WeakReference(activity)
            }
        } catch (e: RuntimeException) {
            AdLog.e("banner could not be shown", e)
            collapse()
            return
        }
        // A banner lives in one slot at a time: this takes it out of the one that had it
        adView.detachFromParent()
        if (ad.spec.format.isCollapsible) {
            clipChildren = false
            clipToPadding = false
            adView.clipChildren = false
            adView.clipToPadding = false
        }
        addView(adView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL))
        visibility = VISIBLE
        displayedAd = ad
    }

    private fun showNative(ad: InlineAd.Native) {
        if (displayedAd === ad && nativeView?.parent === this) {
            visibility = VISIBLE
            return
        }
        clearContent()
        val view = NativeAdBinder.inflate(this, ad.spec.format)
        NativeAdBinder.bind(view, ad.ad)
        addView(view)
        nativeView = view
        visibility = VISIBLE
        displayedAd = ad
    }

    /**
     * Detaches this slot and destroys any loaded or cached ad associated with it (e.g. a collapsible banner
     * when leaving a fragment). Safe to call in `onDestroyView()` before `super.onDestroyView()`.
     */
    fun destroy() {
        if (com.adkit.AdKit.isInitialized) {
            com.adkit.AdKit.slots.destroy(this)
        } else {
            binding?.detach()
            displayedAd?.destroy()
            collapse()
        }
    }

    /** No ad: the slot collapses. */
    internal fun collapse() {
        clearContent()
        visibility = GONE
    }

    /** Takes the ad or shimmer out. The ad itself stays in the module's cache. */
    internal fun clearContent() {
        shimmer?.stopShimmer()
        shimmer = null
        shimmerFormat = null
        // The banner goes back to the cache, holding the application instead of this screen
        (displayedAd as? InlineAd.Banner)?.takeIf { it.adView.parent === this }?.park()
        nativeView = null
        displayedAd = null
        removeAllViews()
    }

    override fun onDetachedFromWindow() {
        shimmer?.stopShimmer()
        super.onDetachedFromWindow()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (shimmer?.parent === this) shimmer?.startShimmer()
    }

    @LayoutRes
    private fun shimmerLayout(format: AdFormat): Int? = when {
        format.isBanner -> R.layout.adkit_shimmer_banner
        format == AdFormat.NATIVE_SMALL -> R.layout.adkit_shimmer_native_small
        format == AdFormat.NATIVE_MEDIUM -> R.layout.adkit_shimmer_native_medium
        format == AdFormat.NATIVE_LARGE -> R.layout.adkit_shimmer_native_large
        else -> null
    }

    private companion object {
        const val DEFAULT_BANNER_MAX_HEIGHT_DP = 132
    }
}

/**
 * A container for banners only (codes 1–6 and 10). A native code in Remote Config, or no value, shows
 * [AdFormat.DEFAULT_BANNER].
 */
class BannerSlotView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AdSlotView(context, attrs, defStyleAttr, SlotAccepts.BANNER)

/**
 * A container for native ads only (codes 7–9). A banner code in Remote Config, or no value, shows
 * [AdFormat.DEFAULT_NATIVE].
 */
class NativeSlotView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AdSlotView(context, attrs, defStyleAttr, SlotAccepts.NATIVE)
