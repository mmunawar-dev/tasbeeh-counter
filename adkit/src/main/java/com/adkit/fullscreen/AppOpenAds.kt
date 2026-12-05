package com.adkit.fullscreen

import android.app.Activity
import android.os.SystemClock
import com.adkit.AdKitCore
import com.adkit.gate.AdGate
import com.adkit.internal.AdLog
import com.adkit.internal.TestUnits
import com.adkit.placement.AdPlacement
import com.adkit.placement.LoadingDialog
import kotlinx.coroutines.launch

/**
 * App open ads.
 *
 * - [enable] once (in `Application.onCreate`): the ad shows when the app comes back to the foreground. Skipped while
 *   another full-screen ad or the consent form is on screen, on [enable]'s `skipOn` screens, after an ad click took
 *   the user out, and during the cooldown (`<key>_cooldown_seconds`, default 30). Without a cached ad it only loads
 *   one for next time. A cached ad expires after 4 h. The first launch is the splash's ([showOnSplash]).
 * - [showOnSplash] on the splash, after consent: loads within [com.adkit.AdKitConfig.splashTimeoutMs] and shows.
 */
class AppOpenAds internal constructor(private val kit: AdKitCore) {

    private val engine = FullScreenEngine(kit, FullScreenFormat.AppOpen)
    private var placement: AdPlacement.AppOpen? = null
    private var skipOn: Set<Class<out Activity>> = emptySet()
    private var skipNext = false
    private var isAdShowing = false
    // Placements preloaded at least once, preloaded again after an offline spell
    private val preloaded = LinkedHashSet<AdPlacement.AppOpen>()

    init {
        kit.watcher.addListener { coldStart -> onForeground(coldStart) }
    }

    /** Shows [placement] whenever the app returns to the foreground, except over [skipOn] screens. */
    fun enable(placement: AdPlacement.AppOpen, skipOn: Set<Class<out Activity>> = emptySet()) {
        this.placement = placement
        this.skipOn = skipOn
    }

    fun disable() {
        placement = null
    }

    /**
     * Skips the next return to the foreground, e.g. before opening the system file picker, share sheet or a
     * permission screen, so no ad greets the user when they come back from it.
     */
    fun skipNextForeground() {
        skipNext = true
    }

    /**
     * Splash: loads the app open ad within [com.adkit.AdKitConfig.splashTimeoutMs] and shows it. [onDone] runs once
     * (true = shown and closed); move on to the next screen there. Call it after
     * [com.adkit.consent.ConsentGate.gatherOnLaunch] has answered.
     */
    fun showOnSplash(activity: Activity, placement: AdPlacement.AppOpen, isShowing:(()->Unit)?=null, onDone: (wasShown: Boolean) -> Unit) {
        val unitId = unitIdOrNull(placement) ?: return onDone(false)
        engine.loadAndShow(
            activity = activity,
            placement = placement,
            unitId = unitId,
            timeoutMs = kit.config.splashTimeoutMs,
            loadingDialog = LoadingDialog.NONE,
            onReward = null, isShown = isShowing,
            afterDismiss = { preload(placement) },
            onDone = onDone,
        )
    }

    /**
     * Loads an app open ad for the next return to the foreground. Never shows the consent form.
     * A preload that can't go out (offline) is tried again when the network is back.
     */
    fun preload(placement: AdPlacement.AppOpen) {
        preloaded += placement
        val unitId = unitIdOrNull(placement) ?: return
        kit.scope.launch { engine.preload(kit.app, unitId, placement.key) }
    }

    internal fun clear() = engine.clear()

    internal fun onNetworkRestored() {
        preloaded.filterNot { isReady(it) }.forEach { preload(it) }
    }

    private fun isReady(placement: AdPlacement.AppOpen): Boolean =
        unitIdOrNull(placement, log = false)?.let { engine.isReady(it) } ?: false

    private fun onForeground(coldStart: Boolean) {
        val clickedAway = kit.adClickedSinceBackground
        kit.adClickedSinceBackground = false
        val placement = placement ?: return
        when {
            coldStart -> return // the splash's
            skipNext -> {
                skipNext = false
                return
            }
            clickedAway -> return AdLog.d("app open: back from an ad click, skipped")
            kit.isFullScreenShowing -> return AdLog.d("app open: another full-screen ad is on, skipped")
            kit.consent.isFormShowing -> return AdLog.d("app open: consent form on screen, skipped")
        }
        val activity = kit.watcher.currentActivity ?: return
        if (skipOn.any { it.isInstance(activity) }) return AdLog.d("app open: skipped on ${activity.javaClass.simpleName}")
        val unitId = unitIdOrNull(placement) ?: return

        val cooldownSeconds = kit.config.flags.long(placement.cooldownKey, DEFAULT_COOLDOWN_SECONDS)
        val sinceLastMs = SystemClock.elapsedRealtime() - kit.lastFullScreenAtMs
        if (kit.lastFullScreenAtMs > 0 && sinceLastMs < cooldownSeconds * 1_000) {
            return AdLog.d("app open: cooldown, ${sinceLastMs / 1000}s of $cooldownSeconds")
        }

        if (!engine.isReady(unitId)) {
            // Never a delayed ad over a screen the user is already using: load it for next time
            preload(placement)
            return
        }
        engine.loadAndShow(
            activity = activity,
            placement = placement,
            unitId = unitId,
            timeoutMs = 0,
            loadingDialog = LoadingDialog.NONE,
            onReward = null,
            afterDismiss = { preload(placement) },
            onDone = {},
        )
    }

    private fun unitIdOrNull(placement: AdPlacement.AppOpen, log: Boolean = true): String? =
        when (val decision = kit.gate.checkFullScreen(placement, TestUnits.APP_OPEN, AdPlacement.APP_OPEN_ID)) {
            is AdGate.Decision.Go -> decision.unitId
            is AdGate.Decision.Blocked -> {
                if (log) AdLog.d("app open[${placement.key}]: ${decision.reason}")
                null
            }
        }

    private companion object {
        const val DEFAULT_COOLDOWN_SECONDS = 30L
    }
}
