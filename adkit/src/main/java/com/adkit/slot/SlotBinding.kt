package com.adkit.slot

import android.app.Activity
import android.view.View
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.adkit.AdKitCore
import com.adkit.gate.AdGate
import com.adkit.internal.AdLog
import com.adkit.internal.BannerSizing
import com.adkit.internal.findActivity
import com.adkit.internal.isAlive
import com.adkit.placement.ReloadPolicy
import com.adkit.ui.AdSlotView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.abs

/**
 * One slot view attached to one placement entry for the life of its owner. Renders the entry's states, watches
 * the slot's width and runs the refresh timer. Main thread only.
 */
internal class SlotBinding(
    private val kit: AdKitCore,
    private val slots: InlineSlots,
    private val owner: LifecycleOwner,
    val slot: AdSlotView,
    val entry: InlineSlots.Entry,
    private val onState: ((SlotState) -> Unit)?,
) : SlotHandle {

    private val job = SupervisorJob(owner.lifecycleScope.coroutineContext[Job])
    private val scope = CoroutineScope(Dispatchers.Main.immediate + job)
    private var requestJob: Job? = null
    private var lastWidthPx = 0
    private var ended = false

    // States emitted before this binding started belong to another slot (another width, a closed screen)
    private val startVersion = entry.currentVersion

    val activity: Activity? get() = slot.context.findActivity()?.takeIf { it.isAlive }

    val screenName: String get() = slot.context.findActivity()?.javaClass?.simpleName.orEmpty()


    // What this slot shows now
    private var lastRendered: SlotState? = null

    /** The owner is visible (started), so a request now is for a screen the user sees. */
    val isVisibleScreen: Boolean get() = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)

    /** The slot is empty for one of [reasons]. */
    fun isEmptyBecause(reasons: Set<UnavailableReason>): Boolean =
        (lastRendered as? SlotState.Unavailable)?.reason in reasons

    private val lifecycleObserver = object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) {
            // Back to a screen whose slot went empty offline: try again if the network is back meanwhile
            if (isEmptyBecause(setOf(UnavailableReason.OFFLINE)) && kit.network.isOnline.value) {
                AdLog.d("${entry.key}: screen visible again and online, requesting again")
                request(InlineSlots.Mode.ATTACH)
            }
        }

        override fun onDestroy(owner: LifecycleOwner) {
            end(changingConfigurations = activity?.isChangingConfigurations == true ||
                slot.context.findActivity()?.isChangingConfigurations == true)
        }
    }

    private val layoutListener = View.OnLayoutChangeListener { _, left, _, right, _, _, _, _, _ ->
        val width = (right - left) - slot.paddingLeft - slot.paddingRight
        onWidth(width)
    }

    fun start() {
        slot.binding?.end(changingConfigurations = false)
        slot.binding = this
        slot.lastEntryKey = entry.key
        entry.bindings += this
        // Flags and the network are read synchronously: ad-free users, switched-off placements and offline slots
        // with nothing cached never see a shimmer
        when (val decision = kit.gate.checkInline(entry.placement, slot.accepts)) {
            is AdGate.Decision.Blocked -> slot.collapse()
            is AdGate.Decision.Go ->
                if (!kit.network.isOnline.value && entry.live == null) slot.collapse() else slot.showShimmer(decision.format)
        }

        owner.lifecycle.addObserver(lifecycleObserver)
        slot.addOnLayoutChangeListener(layoutListener)

        scope.launch {
            entry.state.collect { versioned ->
                if (versioned.version > startVersion) render(versioned.state)
            }
        }
        (entry.placement.reload as? ReloadPolicy.Refresh)?.let { startRefreshTimer(it) }
        request(InlineSlots.Mode.ATTACH)
    }

    fun request(mode: InlineSlots.Mode) {
        if (ended) return
        requestJob?.cancel()
        requestJob = scope.launch {
            runCatching { slots.request(this@SlotBinding, mode) }
                .onFailure { if (it !is kotlinx.coroutines.CancellationException) AdLog.e("${entry.key}: request failed", it) }
        }
    }

    override fun reload() = request(InlineSlots.Mode.RELOAD)

    override fun detach() = end(changingConfigurations = false)

    override fun destroy() = slots.destroy(this)

    /** The ad is being destroyed or parked: take it out of this slot first. */
    fun releaseIfShowing(ad: InlineAd) {
        if (slot.displayedAd === ad) slot.clearContent()
    }

    private fun render(state: SlotState) {
        if (ended) return
        if (state != SlotState.Idle) lastRendered = state
        when (state) {
            SlotState.Idle -> Unit
            is SlotState.Loading -> slot.showShimmer(state.format)
            is SlotState.Ready -> show(state.ad)
            is SlotState.Seen -> show(state.ad)
            is SlotState.Unavailable -> slot.collapse()
        }
        onState?.invoke(state)
    }

    private fun show(ad: InlineAd) {
        val activity = activity ?: return
        if (ad.destroyed) return
        // Another slot of this entry may have it: a banner lives in one AdView at a time
        entry.bindings.filter { it !== this }.forEach { it.releaseIfShowing(ad) }
        slot.showAd(ad, activity)
    }

    private fun onWidth(widthPx: Int) {
        if (widthPx <= 0 || ended) return
        val previous = lastWidthPx
        if (previous == 0) {
            lastWidthPx = widthPx
            return
        }
        val density = slot.resources.displayMetrics.density
        if (abs(widthPx - previous) < WIDTH_TOLERANCE_DP * density) return
        lastWidthPx = widthPx
        val showsBanner = entry.wanted?.format?.isBanner == true
        if (!showsBanner) return
        AdLog.d("${entry.key}: slot width changed, requesting a banner for the new width")
        // Posted: not in the middle of a layout pass. The old banner leaves the slot before the new load.
        slot.post {
            if (ended) return@post
            slot.clearContent()
            request(InlineSlots.Mode.WIDTH_CHANGED)
        }
    }

    /** The slot's content width in dp. Waits up to 1.5 s for its first layout, then uses the window's width. */
    suspend fun measureWidthDp(): Int {
        val density = slot.resources.displayMetrics.density
        if (slot.visibility == View.GONE) slot.visibility = View.INVISIBLE // laid out, not seen
        val contentWidth = { slot.width - slot.paddingLeft - slot.paddingRight }
        val px = contentWidth().takeIf { it > 0 && !slot.isLayoutRequested }
            ?: withTimeoutOrNull(LAYOUT_WAIT_MS) {
                suspendCancellableCoroutine { continuation ->
                    val listener = object : View.OnLayoutChangeListener {
                        override fun onLayoutChange(
                            v: View, l: Int, t: Int, r: Int, b: Int, ol: Int, ot: Int, or: Int, ob: Int,
                        ) {
                            if (r - l <= 0) return
                            v.removeOnLayoutChangeListener(this)
                            // Resumed after the layout pass, so an ad added now gets a proper layout
                            v.post { if (continuation.isActive) continuation.resume(Unit) }
                        }
                    }
                    slot.addOnLayoutChangeListener(listener)
                    continuation.invokeOnCancellation { slot.post { slot.removeOnLayoutChangeListener(listener) } }
                }
                contentWidth().takeIf { it > 0 }
            }
            ?: activity?.let { BannerSizing.windowWidthPx(it) }
            ?: slot.resources.displayMetrics.widthPixels
        lastWidthPx = px
        return (px / density).toInt()
    }

    private fun startRefreshTimer(policy: ReloadPolicy.Refresh) {
        scope.launch {
            // Only while the screen is visible: no requests for a screen in the back stack
            owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                entry.state.collectLatest { versioned ->
                    val state = versioned.state
                    if (state !is SlotState.Seen) return@collectLatest
                    val dueInMs = state.ad.impressionAtMs + policy.everySeconds * 1_000 -
                        android.os.SystemClock.elapsedRealtime()
                    delay(dueInMs.coerceAtLeast(0))
                    AdLog.d("${entry.key}: refresh period over, reloading silently")
                    request(InlineSlots.Mode.REFRESH)
                }
            }
        }
    }

    internal fun end(changingConfigurations: Boolean) {
        if (ended) return
        ended = true
        owner.lifecycle.removeObserver(lifecycleObserver)
        slot.removeOnLayoutChangeListener(layoutListener)
        scope.cancel()
        if (slot.binding === this) {
            slot.binding = null
            slot.clearContent()
        }
        slots.onBindingGone(this, changingConfigurations)
    }

    private companion object {
        const val LAYOUT_WAIT_MS = 1_500L
        const val WIDTH_TOLERANCE_DP = 4
    }
}
