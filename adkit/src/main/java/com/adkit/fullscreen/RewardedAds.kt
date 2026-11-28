package com.adkit.fullscreen

import android.app.Activity
import com.adkit.AdKitCore
import com.adkit.gate.AdGate
import com.adkit.internal.AdLog
import com.adkit.internal.TestUnits
import com.adkit.placement.AdPlacement
import com.adkit.placement.LoadingDialog
import com.adkit.placement.RewardedKind
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardItem
import kotlinx.coroutines.launch

/**
 * Rewarded and rewarded interstitial ads. Show them only when the user taps "watch an ad", with the reward stated
 * before the ad.
 *
 * ```
 * AdKit.rewarded.show(activity, Placements.unlockTheme, onReward = { unlockTheme() }) { result -> … }
 * ```
 */
class RewardedAds internal constructor(private val kit: AdKitCore) {

    enum class Result {
        /** The ad was watched and the reward granted ([show]'s `onReward` ran). */
        EARNED,

        /** The ad was closed before the reward. */
        CLOSED_WITHOUT_REWARD,

        /** No ad (ad-free, off, offline, no consent, no fill or timeout). Tell the user to try again later. */
        NOT_AVAILABLE,
    }

    private val rewarded = FullScreenEngine(kit, FullScreenFormat.Rewarded)
    private val rewardedInterstitial = FullScreenEngine(kit, FullScreenFormat.RewardedInterstitial)

    /**
     * Shows a rewarded ad (behind the loading dialog if it isn't preloaded). [onReward] runs when the user earns it;
     * [onClosed] runs once at the end.
     */
    fun show(
        activity: Activity,
        placement: AdPlacement.Rewarded,
        onReward: (RewardItem) -> Unit,
        onClosed: (Result) -> Unit = {},
    ) {
        val unitId = unitIdOrNull(placement) ?: return onClosed(Result.NOT_AVAILABLE)
        var earned = false
        engineOf(placement).loadAndShow(
            activity = activity,
            placement = placement,
            unitId = unitId,
            timeoutMs = kit.config.loadTimeoutMs,
            loadingDialog = LoadingDialog.WHILE_LOADING,
            onReward = { reward ->
                earned = true
                onReward(reward)
            },
            afterDismiss = null,
            onDone = { shown ->
                onClosed(
                    when {
                        earned -> Result.EARNED
                        shown -> Result.CLOSED_WITHOUT_REWARD
                        else -> Result.NOT_AVAILABLE
                    }
                )
            },
        )
    }

    /**
     * Loads ahead, so the ad shows at once when the user taps. Never shows the consent form.
     * A preload that can't go out (offline) is tried again when the network is back.
     */
    fun preload(placement: AdPlacement.Rewarded) {
        preloaded += placement
        val unitId = unitIdOrNull(placement) ?: return
        kit.scope.launch { engineOf(placement).preload(kit.app, unitId, placement.key) }
    }

    /** True when an ad is ready, e.g. to enable the "watch an ad" button. */
    fun isReady(placement: AdPlacement.Rewarded): Boolean =
        unitIdOrNull(placement, log = false)?.let { engineOf(placement).isReady(it) } ?: false

    // Placements preloaded at least once, preloaded again after an offline spell
    private val preloaded = LinkedHashSet<AdPlacement.Rewarded>()

    internal fun onNetworkRestored() {
        preloaded.filterNot { isReady(it) }.forEach { preload(it) }
    }

    internal fun clear() {
        rewarded.clear()
        rewardedInterstitial.clear()
    }

    private fun engineOf(placement: AdPlacement.Rewarded): FullScreenEngine<*> = when (placement.kind) {
        RewardedKind.REWARDED -> rewarded
        RewardedKind.REWARDED_INTERSTITIAL -> rewardedInterstitial
    }

    private fun unitIdOrNull(placement: AdPlacement.Rewarded, log: Boolean = true): String? {
        val sharedIdKey = when (placement.kind) {
            RewardedKind.REWARDED -> AdPlacement.REWARDED_ID
            RewardedKind.REWARDED_INTERSTITIAL -> AdPlacement.REWARDED_INTERSTITIAL_ID
        }
        return when (val decision = kit.gate.checkFullScreen(placement, TestUnits.rewarded(placement.kind), sharedIdKey)) {
            is AdGate.Decision.Go -> decision.unitId
            is AdGate.Decision.Blocked -> {
                if (log) AdLog.d("rewarded[${placement.key}]: ${decision.reason}")
                null
            }
        }
    }
}
