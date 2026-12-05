package com.adkit.fullscreen

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.adkit.AdKitCore
import com.adkit.analytics.AdAnalytics
import com.adkit.internal.AdLog
import com.adkit.internal.awaitWindowFocus
import com.adkit.internal.isAlive
import com.adkit.internal.isOnline
import com.adkit.internal.mainHandler
import com.adkit.placement.AdPlacement
import com.adkit.placement.LoadingDialog
import com.adkit.ui.LoadingAdDialog
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAd
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.common.Ad
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadResult
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardItem
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAd
import com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAdEventCallback
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

/** Load and show of one full-screen ad type. */
internal sealed class FullScreenFormat<A : Ad>(val name: String, val maxAgeMs: Long) {

    sealed interface Outcome<out A> {
        class Loaded<A>(val ad: A) : Outcome<A>
        class Failed(val error: LoadAdError?) : Outcome<Nothing>
    }

    abstract suspend fun load(unitId: String): Outcome<A>
    abstract fun show(ad: A, activity: Activity, events: FullScreenEvents, onReward: (RewardItem) -> Unit)

    protected fun <T> outcome(result: AdLoadResult<*>, cast: (Any?) -> T?): Outcome<T> = when (result) {
        is AdLoadResult.Success<*> -> cast(result.ad)?.let { Outcome.Loaded(it) } ?: Outcome.Failed(null)
        is AdLoadResult.Failure<*> -> Outcome.Failed(result.error)
    }

    object Interstitial : FullScreenFormat<InterstitialAd>("interstitial", 55 * MINUTE) {
        override suspend fun load(unitId: String) =
            outcome(InterstitialAd.load(AdRequest.Builder(unitId).build())) { it as? InterstitialAd }

        override fun show(ad: InterstitialAd, activity: Activity, events: FullScreenEvents, onReward: (RewardItem) -> Unit) {
            ad.adEventCallback = events
            ad.show(activity)
        }
    }

    object AppOpen : FullScreenFormat<AppOpenAd>("app_open", 4 * 60 * MINUTE) {
        override suspend fun load(unitId: String) =
            outcome(AppOpenAd.load(AdRequest.Builder(unitId).build())) { it as? AppOpenAd }

        override fun show(ad: AppOpenAd, activity: Activity, events: FullScreenEvents, onReward: (RewardItem) -> Unit) {
            ad.adEventCallback = events
            ad.show(activity)
        }
    }

    object Rewarded : FullScreenFormat<RewardedAd>("rewarded", 55 * MINUTE) {
        override suspend fun load(unitId: String) =
            outcome(RewardedAd.load(AdRequest.Builder(unitId).build())) { it as? RewardedAd }

        override fun show(ad: RewardedAd, activity: Activity, events: FullScreenEvents, onReward: (RewardItem) -> Unit) {
            ad.adEventCallback = events
            ad.show(activity) { reward -> onReward(reward) }
        }
    }

    object RewardedInterstitial : FullScreenFormat<RewardedInterstitialAd>("rewarded_interstitial", 55 * MINUTE) {
        override suspend fun load(unitId: String) =
            outcome(RewardedInterstitialAd.load(AdRequest.Builder(unitId).build())) { it as? RewardedInterstitialAd }

        override fun show(
            ad: RewardedInterstitialAd, activity: Activity, events: FullScreenEvents, onReward: (RewardItem) -> Unit,
        ) {
            ad.adEventCallback = events
            ad.show(activity) { reward -> onReward(reward) }
        }
    }

    private companion object {
        const val MINUTE = 60_000L
    }
}

/** One event callback for every full-screen type. The SDK calls it on its own threads: everything moves to main. */
internal class FullScreenEvents(
    private val onShowed: () -> Unit,
    private val onImpression: () -> Unit,
    private val onClicked: () -> Unit,
    private val onPaid: (AdValue) -> Unit,
    private val onDismissed: () -> Unit,
    private val onFailedToShow: (FullScreenContentError) -> Unit,
) : InterstitialAdEventCallback, AppOpenAdEventCallback, RewardedAdEventCallback, RewardedInterstitialAdEventCallback {
    override fun onAdShowedFullScreenContent() { mainHandler.post(onShowed) }
    override fun onAdImpression() { mainHandler.post(onImpression) }
    override fun onAdClicked() { mainHandler.post(onClicked) }
    override fun onAdPaid(value: AdValue) { onPaid(value) }
    override fun onAdDismissedFullScreenContent() { mainHandler.post(onDismissed) }
    override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
        mainHandler.post { onFailedToShow(fullScreenContentError) }
    }
}

/**
 * Cache, load and show for one full-screen type. Ads are cached **per ad unit, process-wide**: any screen can show
 * the ad another screen preloaded. Main thread only.
 */
internal class FullScreenEngine<A : Ad>(private val kit: AdKitCore, private val format: FullScreenFormat<A>) {

    private class Cached<A>(val ad: A, val loadedAtMs: Long)

    private val cache = HashMap<String, Cached<A>>()
    private val inflight = HashMap<String, Deferred<Boolean>>()

    fun isReady(unitId: String): Boolean = peek(unitId) != null

    fun isLoading(unitId: String): Boolean = inflight.containsKey(unitId)

    fun clear() {
        cache.values.forEach { runCatching { it.ad.destroy() } }
        cache.clear()
    }

    private fun peek(unitId: String): A? {
        val cached = cache[unitId] ?: return null
        if (SystemClock.elapsedRealtime() - cached.loadedAtMs > format.maxAgeMs) {
            AdLog.d("${format.name}: cached ad expired")
            cache.remove(unitId)
            runCatching { cached.ad.destroy() }
            return null
        }
        return cached.ad
    }

    private fun take(unitId: String): A? = peek(unitId)?.also { cache.remove(unitId) }

    /** Loads into the cache, sharing a load already running. Gate, internet and consent are the caller's checks. */
    suspend fun ensureLoaded(unitId: String, placementKey: String, screen: String?): Boolean {
        if (peek(unitId) != null) return true
        val running = inflight[unitId]
        val job = running ?: kit.scope.async {
            try {
                kit.sdk.ensureStarted()
                kit.log(AdAnalytics.REQUEST, placementKey, format.name, screen)
                when (val outcome = withContext(Dispatchers.IO) { format.load(unitId) }) {
                    is FullScreenFormat.Outcome.Loaded -> {
                        cache[unitId] = Cached(outcome.ad, SystemClock.elapsedRealtime())
                        kit.log(AdAnalytics.LOADED, placementKey, format.name, screen)
                        true
                    }

                    is FullScreenFormat.Outcome.Failed -> {
                        AdLog.w("${format.name}[$placementKey]: load failed ${outcome.error?.code}: ${outcome.error?.message}")
                        kit.log(
                            AdAnalytics.FAILED, placementKey, format.name, screen,
                            mapOf("error_code" to outcome.error?.code?.name),
                        )
                        false
                    }
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                AdLog.e("${format.name}[$placementKey]: load error", e)
                false
            }
        }.also { job ->
            inflight[unitId] = job
            job.invokeOnCompletion { mainHandler.post { if (inflight[unitId] === job) inflight.remove(unitId) } }
        }
        return job.await()
    }

    /** Preload without a screen: never shows the consent form. */
    suspend fun preload(context: Context, unitId: String, placementKey: String): Boolean {
        if (peek(unitId) != null) return true
        if (!context.isOnline()) return false
        if (!kit.consent.awaitAllowed(context.applicationContext)) return false
        return ensureLoaded(unitId, placementKey, null)
    }

    /**
     * Shows the cached ad, or loads one within [timeoutMs] and shows it. [loadingDialog] decides whether the
     * "Loading ad…" dialog covers the wait (and, with [LoadingDialog.ALWAYS], a preloaded ad too).
     * [onDone] runs exactly once (true = an ad was shown and closed), unless [activity] is destroyed first;
     * [afterDismiss] runs just before it when an ad was closed. A load that times out goes on and is kept for the
     * next show.
     */
    fun loadAndShow(
        activity: Activity,
        placement: AdPlacement,
        unitId: String,
        timeoutMs: Long,
        loadingDialog: LoadingDialog,
        onReward: ((RewardItem) -> Unit)?, isShown:(()->Unit)?=null,
        afterDismiss: (() -> Unit)?,
        onDone: (Boolean) -> Unit,
    ) {
        val doneOnce = AtomicBoolean(false)
        val done = { shown: Boolean -> if (doneOnce.compareAndSet(false, true)) onDone(shown) }

        if (kit.isFullScreenShowing) {
            AdLog.d("${format.name}[${placement.key}]: another full-screen ad is on, skipped")
            done(false)
            return
        }
        kit.isFullScreenShowing = true
        val screen = activity.javaClass.simpleName
        val scope = (activity as? LifecycleOwner)?.lifecycleScope ?: kit.scope

        scope.launch {
            var dialog: LoadingAdDialog? = null
            var handedToAd = false
            try {
                if (peek(unitId) == null) {
                    if (!activity.isOnline()) {
                        AdLog.d("${format.name}[${placement.key}]: offline")
                        done(false)
                        return@launch
                    }
                    // Before the dialog and the timeout: consent may wait for the user's answer
                    if (!kit.consent.awaitAllowed(activity)) {
                        done(false)
                        return@launch
                    }
                    if (loadingDialog != LoadingDialog.NONE) dialog = LoadingAdDialog.show(activity)
                    val loaded = withTimeoutOrNull(timeoutMs) { ensureLoaded(unitId, placement.key, screen) }
                    if (loaded == null) AdLog.d("${format.name}[${placement.key}]: timed out after ${timeoutMs}ms")
                } else if (loadingDialog == LoadingDialog.ALWAYS) {
                    // Preloaded: the dialog still announces the ad
                    dialog = LoadingAdDialog.show(activity)
                }
                // Once shown, the dialog stays its minimum time so it never just flashes
                dialog?.dismissAfterMinimum()
                dialog = null

                // Never over another app: hold the show until the app is back
                if (!kit.watcher.isForeground.value) {
                    AdLog.d("${format.name}[${placement.key}]: app in background, holding the show")
                    kit.watcher.awaitForeground()
                    activity.awaitWindowFocus()
                }
                if (!activity.isAlive) return@launch
                val ad = take(unitId)
                if (ad == null) {
                    done(false)
                    return@launch
                }
                isShown?.invoke()
                handedToAd = true
                show(activity, placement, ad, screen, onReward, afterDismiss, done)
            } finally {
                dialog?.dismiss()
                if (!handedToAd) kit.isFullScreenShowing = false
            }
        }
    }

    private fun show(
        activity: Activity,
        placement: AdPlacement,
        ad: A,
        screen: String,
        onReward: ((RewardItem) -> Unit)?,
        afterDismiss: (() -> Unit)?,
        done: (Boolean) -> Unit,
    ) {
        val key = placement.key
        val events = FullScreenEvents(
            onShowed = {
                kit.log(AdAnalytics.SHOWN, key, format.name, screen)
                kit.fullScreenListener?.onShown(placement, activity)
            },
            onImpression = { kit.log(AdAnalytics.IMPRESSION, key, format.name, screen) },
            onClicked = {
                kit.adClickedSinceBackground = true
                kit.log(AdAnalytics.CLICK, key, format.name, screen)
            },
            onPaid = { value -> kit.config.analytics.onPaid(key, format.name, ad.adUnitId, value) },
            onDismissed = {
                kit.isFullScreenShowing = false
                kit.lastFullScreenAtMs = SystemClock.elapsedRealtime()
                kit.log(AdAnalytics.DISMISSED, key, format.name, screen)
                kit.fullScreenListener?.onDismissed(placement)
                runCatching { ad.destroy() }
                // Before onDone: timers and preloads are in place when the app's callback runs
                afterDismiss?.invoke()
                done(true)
            },
            onFailedToShow = { error ->
                AdLog.w("${format.name}[$key]: show failed ${error.code}: ${error.message}")
                kit.isFullScreenShowing = false
                kit.log(AdAnalytics.SHOW_FAILED, key, format.name, screen, mapOf("error_code" to error.code.toString()))
                runCatching { ad.destroy() }
                done(false)
            },
        )
        val rewardHandler: (RewardItem) -> Unit = { reward ->
            mainHandler.post {
                kit.log(AdAnalytics.REWARD, key, format.name, screen, mapOf("amount" to reward.amount, "type" to reward.type))
                onReward?.invoke(reward)
            }
        }
        try {
            AdLog.i("${format.name}[$key]: showing")
            format.show(ad, activity, events, rewardHandler)
        } catch (e: RuntimeException) {
            AdLog.e("${format.name}[$key]: show threw", e)
            kit.isFullScreenShowing = false
            runCatching { ad.destroy() }
            done(false)
        }
    }
}
