package com.adkit

import android.app.Activity
import android.app.Application
import androidx.lifecycle.LifecycleOwner
import com.adkit.analytics.AdAnalytics
import com.adkit.consent.ConsentGate
import com.adkit.fullscreen.AppOpenAds
import com.adkit.fullscreen.Interstitials
import com.adkit.fullscreen.RewardedAds
import com.adkit.gate.AdGate
import com.adkit.internal.AdLog
import com.adkit.internal.AppForegroundWatcher
import com.adkit.internal.NetworkWatcher
import com.adkit.internal.SdkStarter
import com.adkit.placement.AdPlacement
import com.adkit.slot.InlineSlots
import com.adkit.slot.SlotHandle
import com.adkit.slot.SlotState
import com.adkit.ui.AdSlotView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The one entry point of the ad module.
 *
 * ```
 * // Application.onCreate
 * AdKit.init(this, AdKitConfig(appId = …, useTestUnits = BuildConfig.DEBUG, flags = FirebaseFlagSource(…)))
 *
 * // Splash, every launch
 * AdKit.consent.gatherOnLaunch(this) { AdKit.appOpen.showOnSplash(this, Placements.splashOpen) { openHome() } }
 *
 * // A screen: one line per slot (BannerSlotView / NativeSlotView / AdSlotView in XML)
 * binding.topSlot.attach(viewLifecycleOwner, Placements.homeTop)
 *
 * // A user action
 * AdKit.interstitials.showOnAction(requireActivity(), Placements.openItem) { openItem() }
 * ```
 */
object AdKit {

    @Volatile
    private var core: AdKitCore? = null

    internal val requireCore: AdKitCore
        get() = core ?: error("Call AdKit.init(application, config) in Application.onCreate first")

    val isInitialized: Boolean get() = core != null

    val config: AdKitConfig get() = requireCore.config

    /** Google UMP consent: gather on launch, privacy options. */
    val consent: ConsentGate get() = requireCore.consent

    /** Banner and native slots. */
    val slots: InlineSlots get() = requireCore.slots

    val interstitials: Interstitials get() = requireCore.interstitials
    val appOpen: AppOpenAds get() = requireCore.appOpen
    val rewarded: RewardedAds get() = requireCore.rewarded

    /** Hooks when a full-screen ad shows / closes, e.g. to count ads for session premium. */
    var fullScreenListener: FullScreenListener?
        get() = requireCore.fullScreenListener
        set(value) {
            requireCore.fullScreenListener = value
        }

    /**
     * Stores the config and starts the Remote Config fetch (through [AdKitConfig.flags]). The Ads SDK itself starts
     * later, on the first request that consent allows. Call once, in `Application.onCreate`.
     */
    @Synchronized
    fun init(app: Application, config: AdKitConfig) {
        if (core != null) {
            AdLog.w("AdKit.init called twice, ignored")
            return
        }
        AdLog.enabled = config.logging
        core = AdKitCore(app, config).also { it.start() }
        AdLog.i("AdKit initialized (testUnits=${config.useTestUnits})")
    }

    /**
     * Call after the user's ad-free state changes (purchase, restore, session premium ends). Becoming ad-free
     * destroys every cached ad and collapses every slot; losing it lets the next requests load ads again.
     */
    fun onAdFreeChanged() = requireCore.onAdFreeChanged()

    /** Waits for the first Remote Config fetch (or the timeout). Use it on the splash before the first ad. */
    suspend fun awaitFlags(timeoutMs: Long = 3_000): Boolean = config.flags.awaitReady(timeoutMs)

    /** Detaches [slot] and destroys any loaded or cached ad associated with it. */
    @JvmStatic
    fun destroy(slot: AdSlotView) = slot.destroy()

    /** Detaches every slot bound to [placement] (and [instance]) and destroys its cached ads. */
    @JvmStatic
    @JvmOverloads
    fun destroy(placement: AdPlacement.Inline, instance: String = "") {
        if (isInitialized) slots.destroy(placement, instance)
    }
}

/** Shortcut for [InlineSlots.attach]: `binding.slot.attach(viewLifecycleOwner, Placements.homeTop)`. */
fun AdSlotView.attach(
    owner: LifecycleOwner,
    placement: AdPlacement.Inline,
    instance: String = "",
    onState: ((SlotState) -> Unit)? = null,
): SlotHandle = AdKit.slots.attach(owner, placement, this, instance, onState)

/** Hooks for the app's own counters (e.g. session premium after N ads). Called on the main thread. */
interface FullScreenListener {
    fun onShown(placement: AdPlacement, activity: Activity)
    fun onDismissed(placement: AdPlacement)
}

/** Shared state of the module. Main thread for everything that isn't marked otherwise. */
internal class AdKitCore(val app: Application, val config: AdKitConfig) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val gate = AdGate(config)
    val consent = ConsentGate(config)
    val sdk = SdkStarter(app, config, scope)
    val watcher = AppForegroundWatcher(app)
    val network = NetworkWatcher(app)

    val slots = InlineSlots(this)
    val interstitials = Interstitials(this)
    val appOpen = AppOpenAds(this)
    val rewarded = RewardedAds(this)

    var fullScreenListener: FullScreenListener? = null

    /** A full-screen ad (any format) is on screen or about to show. */
    @Volatile
    var isFullScreenShowing = false

    /** When the last full-screen ad was dismissed (elapsed ms), for caps and the app open cooldown. */
    @Volatile
    var lastFullScreenAtMs = 0L

    /** An ad was clicked: the next return to the foreground comes from the ad, so no app open ad then. */
    @Volatile
    var adClickedSinceBackground = false

    fun start() {
        scope.launch {
            config.flags.updates.collect { keys -> slots.onFlagsChanged(keys) }
        }
        network.addListener { onNetworkRestored() }
    }

    /**
     * The network is back (e.g. the app started offline). In order: the consent update missed at launch, the
     * Remote Config fetch that failed, the slots on screen left empty, and the preloads that couldn't go out.
     * Ads appear live, not on the next navigation.
     */
    private fun onNetworkRestored() {
        if (gate.isAdFree) return
        // Never a consent form over a backgrounded app
        if (watcher.isForeground.value) consent.onNetworkRestored(watcher.currentActivity)
        config.flags.onNetworkRestored()
        slots.onNetworkRestored()
        interstitials.onNetworkRestored()
        appOpen.onNetworkRestored()
        rewarded.onNetworkRestored()
    }

    fun onAdFreeChanged() {
        if (gate.isAdFree) {
            AdLog.i("ad-free now: releasing every ad")
            slots.releaseAllForAdFree()
            interstitials.clear()
            appOpen.clear()
            rewarded.clear()
        } else {
            slots.requestAllBound()
        }
    }

    fun log(event: String, placementKey: String, format: String, screen: String? = null, extra: Map<String, Any?> = emptyMap()) {
        AdLog.d("event $event [$placementKey/$format]${if (extra.isEmpty()) "" else " $extra"}")
        // Firebase gets "<placement>_<action>", e.g. open_list_impression, cleaned to a name it accepts
        config.analytics.log(
            AdAnalytics.eventName(placementKey, event),
            mapOf("placement" to placementKey, "ad_format" to format, "screen" to screen) + extra,
        )
    }
}
