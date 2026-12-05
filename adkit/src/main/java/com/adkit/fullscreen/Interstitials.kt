package com.adkit.fullscreen

import android.app.Activity
import android.os.SystemClock
import com.adkit.AdKitCore
import com.adkit.gate.AdGate
import com.adkit.internal.AdLog
import com.adkit.internal.TestUnits
import com.adkit.placement.AdPlacement
import com.adkit.placement.InterstitialInterval
import kotlinx.coroutines.launch

/**
 * Interstitial ads. One ad per ad unit for the whole process: any screen can show the ad another screen preloaded.
 *
 * ```
 * // On a button click: the interval gate decides, then the ad shows; onContinue runs once, after it
 * AdKit.interstitials.showOnAction(activity, Placements.openDetail) { wasShown -> openDetail() }
 * ```
 *
 * The gate is the placement's [InterstitialInterval]: a **time interval** started when an ad is dismissed, or a
 * **click counter**. [nextAd] tells where a placement stands.
 */
class Interstitials internal constructor(private val kit: AdKitCore) {

    /** Where a placement stands before the next click ([nextAd]). */
    sealed interface NextAd {
        /** The next click shows an ad (if one loads). */
        data object OnNextClick : NextAd

        /** Time interval running: clicks show no ad for [seconds] more. */
        data class AfterSeconds(val seconds: Long) : NextAd

        /** Click counter: the next [clicks] clicks show no ad; the one after does. */
        data class AfterClicks(val clicks: Long) : NextAd

        /** No ad at all: ad-free, switched off, or no ad unit. */
        data object Never : NextAd
    }

    private val engine = FullScreenEngine(kit, FullScreenFormat.Interstitial)

    // Click counter: clicks skipped per placement since its last ad. Main thread.
    private val skippedClicks = HashMap<String, Long>()

    // Time interval: when the last interstitial (any placement) was dismissed, elapsed ms. 0 = none yet.
    private var lastClosedAtMs = 0L

    // Placements preloaded at least once, preloaded again after an offline spell
    private val preloaded = LinkedHashSet<AdPlacement.Interstitial>()

    /**
     * Interstitial after a user action, at a natural break. In order:
     * 1. ad-free / `<key>_enabled` / ad unit;
     * 2. the interval gate ([AdPlacement.Interstitial.interval]): time interval or click counter;
     * 3. consent, then the loading dialog ([AdPlacement.Interstitial.loadingDialog]), load within the timeout, show.
     *
     * [onContinue] runs exactly once: at once when no ad shows (`false`), or after the ad is closed (`true`), so open
     * the next screen there. It doesn't run if [activity] is destroyed first.
     */
    fun showOnAction(activity: Activity, placement: AdPlacement.Interstitial,isShowing: () -> Unit, onContinue: (wasShown: Boolean) -> Unit) {
        val unitId = unitIdOrNull(placement) ?: return onContinue(false)
        if (!passIntervalGate(placement)) return onContinue(false)

        launchShow(activity, placement, unitId,{isShowing.invoke()}) { shown ->
            // Only a shown ad resets the gate: after a failure the next click tries again
            if (shown) skippedClicks[placement.key] = 0
            onContinue(shown)
        }
    }

    /**
     * Shows an interstitial now, without the interval gate (e.g. a splash interstitial). Same flags, consent,
     * timeout and background rules as [showOnAction]. A shown ad still starts the time interval.
     */
    fun show(activity: Activity, placement: AdPlacement.Interstitial,isShowing: () -> Unit, onContinue: (wasShown: Boolean) -> Unit) {
        val unitId = unitIdOrNull(placement) ?: return onContinue(false)
        launchShow(activity, placement, unitId,{isShowing.invoke()}, onContinue)
    }

    /**
     * Loads an ad for [placement] ahead of the action (e.g. on the screen before). Never shows the consent form.
     * A preload that can't go out (offline) is tried again when the network is back.
     */
    fun preload(placement: AdPlacement.Interstitial) {
        preloaded += placement
        val unitId = unitIdOrNull(placement) ?: return
        kit.scope.launch { engine.preload(kit.app, unitId, placement.key) }
    }

    /** Where [placement] stands: an ad on the next click, after some seconds, after some clicks, or never. */
    fun nextAd(placement: AdPlacement.Interstitial): NextAd {
        if (unitIdOrNull(placement, log = false) == null) return NextAd.Never
        return when (placement.interval) {
            is InterstitialInterval.Time -> {
                val leftMs = timeLeftMs(placement)
                if (leftMs > 0) NextAd.AfterSeconds((leftMs + 999) / 1_000) else NextAd.OnNextClick
            }

            is InterstitialInterval.Clicks -> {
                val left = intervalValue(placement) - (skippedClicks[placement.key] ?: 0)
                if (left > 0) NextAd.AfterClicks(left) else NextAd.OnNextClick
            }
        }
    }

    internal fun clear() = engine.clear()

    internal fun onNetworkRestored() {
        preloaded.filterNot { placement -> unitIdOrNull(placement, log = false)?.let { engine.isReady(it) } == true }
            .forEach { preload(it) }
    }

    // ---- internals (main thread) ----

    /** Seconds ([InterstitialInterval.Time]) or clicks ([InterstitialInterval.Clicks]), Remote Config first. */
    private fun intervalValue(placement: AdPlacement.Interstitial): Long {
        val declared = when (val interval = placement.interval) {
            is InterstitialInterval.Time -> interval.seconds
            is InterstitialInterval.Clicks -> interval.clicks
        }
        return kit.config.flags.long(placement.intervalKey, declared).coerceAtLeast(0)
    }

    private fun timeLeftMs(placement: AdPlacement.Interstitial): Long {
        if (lastClosedAtMs == 0L) return 0 // no interstitial yet: the first click shows one
        return intervalValue(placement) * 1_000 - (SystemClock.elapsedRealtime() - lastClosedAtMs)
    }

    /** True when this click may show an ad. A skipped click is counted here. */
    private fun passIntervalGate(placement: AdPlacement.Interstitial): Boolean {
        val key = placement.key
        return when (placement.interval) {
            is InterstitialInterval.Time -> {
                val leftMs = timeLeftMs(placement)
                if (leftMs > 0) AdLog.d("interstitial[$key]: time interval, ${(leftMs + 999) / 1000}s left, no ad")
                leftMs <= 0
            }

            is InterstitialInterval.Clicks -> {
                val clicks = intervalValue(placement)
                val skipped = skippedClicks[key] ?: 0
                if (skipped < clicks) {
                    skippedClicks[key] = skipped + 1
                    AdLog.d("interstitial[$key]: click counter, skipped ${skipped + 1} of $clicks, no ad")
                    false
                } else {
                    true
                }
            }
        }
    }

    private fun launchShow(
        activity: Activity,
        placement: AdPlacement.Interstitial,
        unitId: String,isShowing :(()->Unit),
        onContinue: (Boolean) -> Unit,
    ) {
        engine.loadAndShow(
            activity = activity,
            placement = placement,
            unitId = unitId,
            timeoutMs = kit.config.loadTimeoutMs,
            loadingDialog = placement.loadingDialog,
            onReward = null,isShown = isShowing,
            afterDismiss = {
                // The time interval starts when the ad is dismissed. Keep this: without it lastClosedAtMs stays 0
                // and InterstitialInterval.Time lets every click through.
                lastClosedAtMs = SystemClock.elapsedRealtime()
                // The next ad loads meanwhile
//                preload(placement)
            },
            onDone = onContinue,
        )
    }

    private fun unitIdOrNull(placement: AdPlacement.Interstitial, log: Boolean = true): String? =
        when (val decision = kit.gate.checkFullScreen(placement, TestUnits.INTERSTITIAL, AdPlacement.INTERSTITIAL_ID)) {
            is AdGate.Decision.Go -> decision.unitId
            is AdGate.Decision.Blocked -> {
                if (log) AdLog.d("interstitial[${placement.key}]: ${decision.reason}")
                null
            }
        }
}
