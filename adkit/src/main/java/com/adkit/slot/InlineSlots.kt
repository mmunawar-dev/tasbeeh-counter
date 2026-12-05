package com.adkit.slot

import android.app.Activity
import android.content.MutableContextWrapper
import android.os.Bundle
import android.view.ViewGroup
import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.adkit.AdFormat
import com.adkit.AdKitCore
import com.adkit.analytics.AdAnalytics
import com.adkit.gate.AdGate
import com.adkit.internal.AdLog
import com.adkit.internal.BannerSizing
import com.adkit.internal.isOnline
import com.adkit.internal.mainHandler
import com.adkit.placement.AdPlacement
import com.adkit.placement.ReloadPolicy
import com.adkit.ui.AdSlotView
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdChoicesPlacement
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.VideoOptions
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoader
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoaderCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdRequest
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Banner and native slots. A slot is an [AdSlotView] (or [com.adkit.ui.BannerSlotView] /
 * [com.adkit.ui.NativeSlotView]) in XML, attached to a placement in one line:
 *
 * ```
 * AdKit.slots.attach(viewLifecycleOwner, Placements.homeTop, binding.topSlot)
 * ```
 *
 * What attach does for the screen:
 * - reads the placement's format from Remote Config (Long, see [AdFormat]) and loads that banner type or native size;
 * - renders the state: shimmer while loading, the ad when ready, the slot collapsed (GONE) when there is none;
 * - re-requests when the slot's width changes (rotation without recreation, split screen, list rows), clearing the
 *   slot first, and keeps one banner per width so turning back shows the same ad;
 * - follows the placement's [ReloadPolicy] (silent refresh keeps the old ad if the reload fails);
 * - re-requests when the placement's Remote Config keys change in real time;
 * - releases the slot when the owner is destroyed. The cached ad stays or goes by the policy.
 *
 * Several slots of one placement on screen at once (a list, a pager) each need their own [instance] key.
 */
class InlineSlots internal constructor(private val kit: AdKitCore) {

    internal class Versioned(val version: Long, val state: SlotState)

    /** Cache and state of one placement + instance. Main thread only. */
    internal class Entry(val key: String, val placement: AdPlacement.Inline) {
        private var version = 0L
        val state = MutableStateFlow(Versioned(0, SlotState.Idle))
        val currentVersion: Long get() = version

        var live: InlineAd? = null
        val parked = LinkedHashMap<Int, InlineAd>() // banner width dp → the ad of that width
        var wanted: Spec? = null
        var inflight: Spec? = null
        val bindings = LinkedHashSet<SlotBinding>()

        fun emit(newState: SlotState) {
            state.value = Versioned(++version, newState)
        }
    }

    internal enum class Mode { ATTACH, WIDTH_CHANGED, FLAGS_CHANGED, REFRESH, RELOAD }

    private val entries = HashMap<String, Entry>()

    /**
     * Attaches [slot] to [placement] for the life of [owner] (use `viewLifecycleOwner` in fragments).
     * Attaching the same view again replaces its previous binding, so list adapters can call it on every bind.
     *
     * @param instance separates several slots of one placement on screen at once (e.g. the row position).
     * @param onState every state the slot renders, e.g. to move other UI when the ad appears.
     */
    fun attach(
        owner: LifecycleOwner,
        placement: AdPlacement.Inline,
        slot: AdSlotView,
        instance: String = "",
        onState: ((SlotState) -> Unit)? = null,
    ): SlotHandle {
        val entry = entryFor(placement, instance)
        val binding = SlotBinding(kit, this, owner, slot, entry, onState)
        if (owner.lifecycle.currentState == Lifecycle.State.DESTROYED) return binding
        binding.start()
        return binding
    }

    /**
     * Detaches [slot] and destroys any loaded or cached ad associated with it (even when its placement uses
     * [ReloadPolicy.ReuseShownAd]).
     */
    fun destroy(slot: AdSlotView) {
        val b = slot.binding
        if (b != null) {
            destroy(b)
            return
        }
        val key = slot.lastEntryKey
        slot.lastEntryKey = null
        slot.collapse()
        if (key != null) {
            entries[key]?.let { entry ->
                if (entry.bindings.isEmpty()) {
                    clearEntry(entry)
                    entry.emit(SlotState.Idle)
                }
            }
        }
    }

    /**
     * Detaches every slot bound to [placement] (and [instance]) and destroys its cached ads.
     */
    fun destroy(placement: AdPlacement.Inline, instance: String = "") {
        val entry = entries[keyOf(placement, instance)] ?: return
        entry.bindings.toList().forEach {
            it.slot.lastEntryKey = null
            it.end(changingConfigurations = false)
            it.slot.collapse()
        }
        clearEntry(entry)
        entry.emit(SlotState.Idle)
    }

    internal fun destroy(binding: SlotBinding) {
        val entry = binding.entry
        binding.slot.lastEntryKey = null
        binding.end(changingConfigurations = false)
        if (entry.bindings.isEmpty()) {
            clearEntry(entry)
            entry.emit(SlotState.Idle)
        }
        binding.slot.collapse()
    }

    // ---- internals (main thread) ----

    /** Ad-free now: every cached ad is destroyed and every slot collapses. */
    internal fun releaseAllForAdFree() {
        entries.values.forEach { entry ->
            clearEntry(entry)
            entry.emit(SlotState.Unavailable(UnavailableReason.AD_FREE))
        }
    }

    internal fun requestAllBound() {
        entries.values.flatMap { it.bindings }.forEach { it.request(Mode.ATTACH) }
    }

    /**
     * The network is back: visible slots left empty offline (or by a failed or consent-less request) request again,
     * so the ad appears live instead of on the next navigation. Slots on screens in the back stack request when
     * their screen starts again ([SlotBinding]).
     */
    internal fun onNetworkRestored() {
        entries.values.flatMap { it.bindings }
            .filter { it.isVisibleScreen && it.isEmptyBecause(RETRY_ON_RECONNECT) }
            .forEach {
                AdLog.d("${it.entry.key}: back online, requesting again")
                it.request(Mode.ATTACH)
            }
    }

    internal fun onFlagsChanged(keys: Set<String>) {
        entries.values.forEach { entry ->
            if (entry.bindings.isEmpty()) return@forEach
            if (kit.gate.keysOf(entry.placement).none { it in keys }) return@forEach
            AdLog.d("${entry.key}: Remote Config changed, requesting again")
            entry.bindings.forEach { it.request(Mode.FLAGS_CHANGED) }
        }
    }

    private fun keyOf(placement: AdPlacement.Inline, instance: String) =
        if (instance.isEmpty()) placement.key else "${placement.key}#$instance"

    private fun entryFor(placement: AdPlacement.Inline, instance: String): Entry =
        entries.getOrPut(keyOf(placement, instance)) { Entry(keyOf(placement, instance), placement) }

    /** The request every slot goes through. Suspends for the slot's width, consent and the SDK start. */
    internal suspend fun request(binding: SlotBinding, mode: Mode) {
        val entry = binding.entry
        val placement = entry.placement
        val activity = binding.activity ?: return

        // 1–3: ad-free, flag / format, unit id
        val decision = kit.gate.checkInline(placement, binding.slot.accepts)
        if (decision is AdGate.Decision.Blocked) {
            AdLog.d("${entry.key}: unavailable, ${decision.reason}")
            clearEntry(entry)
            entry.emit(SlotState.Unavailable(decision.reason))
            return
        }
        decision as AdGate.Decision.Go
        val format = decision.format

        // Offline with nothing cached: nothing to show, so no layout work either. Retried when the network is back.
        if (entry.live == null && entry.parked.isEmpty() && !activity.isOnline()) {
            AdLog.d("${entry.key}: offline, nothing cached")
            entry.emit(SlotState.Unavailable(UnavailableReason.OFFLINE))
            return
        }

        val widthDp = if (format.isBanner) binding.measureWidthDp() else 0
        val maxHeightDp = if (format == AdFormat.BANNER_INLINE_FIXED) binding.slot.bannerMaxHeightDp else 0
        val spec = Spec(format, decision.unitId, widthDp, maxHeightDp)
        entry.wanted = spec
        dropStaleParked(entry, spec)

        // The live ad was requested for another width (turned screen) or another format / unit (Remote Config)
        entry.live?.let { live ->
            if (live.spec == spec) return@let
            entry.live = null
            if (live.spec.sameExceptWidth(spec)) park(entry, live) else destroy(entry, live)
            val turnedBack = entry.parked.remove(spec.widthDp)
            if (turnedBack != null) {
                AdLog.d("${entry.key}: back to ${spec.widthDp}dp, showing its ad again")
                entry.live = turnedBack
                entry.emit(showing(turnedBack))
                return
            }
        }

        val live = entry.live
        val keep = when (mode) {
            Mode.FLAGS_CHANGED -> live != null
            Mode.REFRESH, Mode.RELOAD -> false
            else -> live != null && isServable(live, placement.reload)
        }
        if (live != null && keep) {
            AdLog.d("${entry.key}: serving the cached ad $live")
            entry.emit(showing(live))
            return
        }

        if (entry.inflight == spec) {
            AdLog.d("${entry.key}: already loading $format, waiting for it")
            if (live == null) entry.emit(SlotState.Loading(format))
            return
        }

        // 4: internet. A cached ad (even seen) stands in.
        if (!activity.isOnline()) {
            AdLog.d("${entry.key}: offline")
            keepOrFail(entry, live, spec, UnavailableReason.OFFLINE)
            return
        }

        // 5: consent (may show the form on this screen), 6: SDK
        if (!kit.consent.awaitAllowed(activity)) {
            keepOrFail(entry, live, spec, UnavailableReason.NO_CONSENT)
            return
        }
        kit.sdk.ensureStarted()

        // Another request may have changed things while this one waited
        if (entry.wanted != spec || entry.inflight == spec) return
        if (!activity.isAlive()) return

        val silent = (mode == Mode.REFRESH || mode == Mode.RELOAD) && live != null
        if (!silent) entry.emit(SlotState.Loading(format))
        load(entry, spec, activity, binding.screenName)
    }

    private fun Activity.isAlive() = !isFinishing && !isDestroyed

    private fun showing(ad: InlineAd): SlotState = if (ad.impressed) SlotState.Seen(ad) else SlotState.Ready(ad)

    private fun isServable(ad: InlineAd, policy: ReloadPolicy): Boolean = when (policy) {
        ReloadPolicy.FreshAfterImpression -> !ad.impressed
        ReloadPolicy.ReuseShownAd -> true
        is ReloadPolicy.Refresh -> !ad.impressed || elapsedSince(ad.impressionAtMs) < policy.everySeconds * 1_000
    }

    private fun fits(ad: InlineAd, spec: Spec) =
        ad.spec.sameExceptWidth(spec) && ad.spec.widthDp <= spec.widthDp

    /** Keeps [live] on screen when a request can't go out, or reports [reason]. */
    private fun keepOrFail(entry: Entry, live: InlineAd?, spec: Spec, reason: UnavailableReason) {
        if (live != null && fits(live, spec)) {
            restartRefreshClock(entry, live)
            entry.emit(showing(live))
        } else {
            entry.emit(SlotState.Unavailable(reason))
        }
    }

    // A refresh that couldn't go out is retried a full period later, not at once
    private fun restartRefreshClock(entry: Entry, ad: InlineAd) {
        if (entry.placement.reload is ReloadPolicy.Refresh && ad.impressed) ad.impressionAtMs = SystemClock.elapsedRealtime()
    }

    private fun load(entry: Entry, spec: Spec, activity: Activity, screen: String) {
        entry.inflight = spec
        val formatName = spec.format.name.lowercase()
        kit.log(AdAnalytics.REQUEST, entry.placement.key, formatName, screen)
        AdLog.i("${entry.key}: loading $spec")

        val finished = AtomicBoolean(false)
        fun settleOnMain(ad: InlineAd?, error: LoadAdError?) {
            if (!finished.compareAndSet(false, true)) return
            mainHandler.post { settle(entry, spec, ad, error, screen) }
        }

        if (spec.format.isBanner) {
            val adSize = BannerSizing.adSize(activity, spec.format, spec.widthDp, spec.maxHeightDp)
            val builder = BannerAdRequest.Builder(spec.unitId, adSize)
            if (spec.format.isCollapsible) {
                val side = if (spec.format == AdFormat.BANNER_COLLAPSIBLE_TOP) "top" else "bottom"
                builder.setGoogleExtrasBundle(Bundle().apply { putString("collapsible", side) })
            }
            // The view travels with the ad; its context follows the screen showing it (see InlineAd.Banner)
            val adView = AdView(MutableContextWrapper(activity)).apply {
                descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
            }
            adView.loadAd(builder.build(), object : AdLoadCallback<BannerAd> {
                override fun onAdLoaded(ad: BannerAd) =
                    settleOnMain(InlineAd.Banner(ad, adView, spec, entry.placement.key), null)

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    mainHandler.post { runCatching { adView.destroy() } }
                    settleOnMain(null, adError)
                }
            })
        } else {
            // AdChoices top right (the layouts keep that corner free); video ads start muted
            val request = NativeAdRequest.Builder(spec.unitId, listOf(NativeAd.NativeAdType.NATIVE))
                .setAdChoicesPlacement(AdChoicesPlacement.TOP_RIGHT)
                .setVideoOptions(VideoOptions.Builder().setStartMuted(true).build())
                .build()
            NativeAdLoader.load(request, object : NativeAdLoaderCallback {
                override fun onNativeAdLoaded(nativeAd: NativeAd) =
                    settleOnMain(InlineAd.Native(nativeAd, spec, entry.placement.key), null)

                override fun onAdFailedToLoad(adError: LoadAdError) = settleOnMain(null, adError)
            })
        }
    }

    private fun settle(entry: Entry, spec: Spec, ad: InlineAd?, error: LoadAdError?, screen: String) {
        if (entry.inflight == spec) entry.inflight = null
        val formatName = spec.format.name.lowercase()

        if (ad == null) {
            AdLog.w("${entry.key}: load failed ${error?.code}: ${error?.message}")
            kit.log(AdAnalytics.FAILED, entry.placement.key, formatName, screen, mapOf("error_code" to error?.code?.name))
            if (entry.wanted != spec) return // the slot wants something else now and requests it itself
            keepOrFail(entry, entry.live, spec, UnavailableReason.FAILED)
            return
        }

        kit.log(AdAnalytics.LOADED, entry.placement.key, formatName, screen)
        listen(entry, ad, screen)

        // Ad-free or switched off while loading
        if (kit.gate.isAdFree) {
            ad.destroy()
            return
        }
        val wanted = entry.wanted
        if (wanted != null && wanted != spec) {
            // The screen turned (or the format changed) while this loaded: keep it for the turn back, or drop it
            if (spec.sameExceptWidth(wanted) && spec.format.isBanner) park(entry, ad) else ad.destroy()
            return
        }
        entry.live?.takeIf { it !== ad }?.let { destroy(entry, it) }
        entry.live = ad
        entry.emit(SlotState.Ready(ad))
    }

    private fun listen(entry: Entry, ad: InlineAd, screen: String) {
        val key = entry.placement.key
        val formatName = ad.spec.format.name.lowercase()
        val onImpression = {
            mainHandler.post {
                if (ad.impressed || ad.destroyed) return@post
                ad.impressed = true
                ad.impressionAtMs = SystemClock.elapsedRealtime()
                kit.log(AdAnalytics.IMPRESSION, key, formatName, screen)
                if (entry.live === ad) entry.emit(SlotState.Seen(ad))
            }
            Unit
        }
        val onClick = {
            kit.adClickedSinceBackground = true
            kit.log(AdAnalytics.CLICK, key, formatName, screen)
        }
        val onPaid = { value: AdValue ->
            kit.config.analytics.onPaid(key, formatName, ad.spec.unitId, value)
        }
        when (ad) {
            is InlineAd.Banner -> ad.ad.adEventCallback = object : BannerAdEventCallback {
                override fun onAdImpression() = onImpression()
                override fun onAdClicked() = onClick()
                override fun onAdPaid(value: AdValue) = onPaid(value)
            }

            is InlineAd.Native -> ad.ad.adEventCallback = object : NativeAdEventCallback {
                override fun onAdImpression() = onImpression()
                override fun onAdClicked() = onClick()
                override fun onAdPaid(value: AdValue) = onPaid(value)
            }
        }
    }

    private fun park(entry: Entry, ad: InlineAd) {
        AdLog.d("${entry.key}: keeping $ad for the turn back")
        entry.bindings.forEach { it.releaseIfShowing(ad) }
        entry.parked.put(ad.spec.widthDp, ad)?.takeIf { it !== ad }?.destroy()
        // One ad per orientation is enough
        while (entry.parked.size > MAX_PARKED) {
            val oldest = entry.parked.keys.first()
            entry.parked.remove(oldest)?.destroy()
        }
    }

    private fun dropStaleParked(entry: Entry, spec: Spec) {
        val stale = entry.parked.filterValues { !it.spec.sameExceptWidth(spec) }
        stale.forEach { (width, ad) ->
            entry.parked.remove(width)
            ad.destroy()
        }
    }

    private fun destroy(entry: Entry, ad: InlineAd) {
        entry.bindings.forEach { it.releaseIfShowing(ad) }
        ad.destroy()
    }

    private fun clearEntry(entry: Entry) {
        entry.live?.let { destroy(entry, it) }
        entry.live = null
        entry.parked.values.forEach { destroy(entry, it) }
        entry.parked.clear()
        entry.wanted = null
    }

    /** A binding ended. The last one of a screen that closes for good drops what won't be shown again. */
    internal fun onBindingGone(binding: SlotBinding, changingConfigurations: Boolean) {
        val entry = binding.entry
        entry.bindings.remove(binding)
        if (entry.bindings.isNotEmpty() || changingConfigurations) return

        entry.wanted = null
        entry.parked.values.forEach { it.destroy() }
        entry.parked.clear()
        val live = entry.live ?: return
        if (!isServable(live, entry.placement.reload)) {
            AdLog.d("${entry.key}: screen closed, dropping $live")
            live.destroy()
            entry.live = null
            entry.emit(SlotState.Idle)
        }
    }

    private fun elapsedSince(timeMs: Long) = SystemClock.elapsedRealtime() - timeMs

    private companion object {
        const val MAX_PARKED = 2

        // Empty slots worth another request once the network is back
        val RETRY_ON_RECONNECT = setOf(
            UnavailableReason.OFFLINE, UnavailableReason.FAILED, UnavailableReason.NO_CONSENT,
        )
    }
}

/** What [InlineSlots.attach] returns. */
interface SlotHandle {
    /** Loads a fresh ad, keeping the current one on screen until it lands. */
    fun reload()

    /** Ends the binding early (it ends by itself with the owner). */
    fun detach()

    /** Ends the binding and destroys any loaded or cached ad for this slot. */
    fun destroy()
}
