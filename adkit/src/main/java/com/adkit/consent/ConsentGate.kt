package com.adkit.consent

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import com.adkit.AdKitConfig
import com.adkit.internal.AdLog
import com.adkit.internal.findActivity
import com.adkit.internal.isAlive
import com.adkit.internal.mainHandler
import com.adkit.internal.runOnMain
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentInformation.ConsentStatus
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.FormError
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Google UMP consent (GDPR, US states), inside the module.
 *
 * - [gatherOnLaunch] on **every launch**, from the first screen: refreshes consent info and shows the form only when
 *   an answer is missing.
 * - [awaitAllowed] runs before **every** ad request. If consent doesn't allow ads, it gathers consent again on that
 *   screen, so a failed launch update costs one request, not the whole session.
 * - Concurrent calls share one request; each request has an id, so a late answer from a dead screen is ignored.
 * - Backstop timers: 60 s for an update, up to 5 min while the user reads the form. The host is never stranded.
 * - If the user closes the form without answering, ads don't reopen it until the next [gatherOnLaunch].
 * - Ad-free users are never asked ([AdKitConfig.isAdFree]).
 * - [isPrivacyOptionsRequired] / [showPrivacyOptions] back the "Privacy settings" entry.
 */
class ConsentGate internal constructor(private val config: AdKitConfig) {

    /** Outcome of [gatherOnLaunch]. [canRequestAds] is what matters for ads. */
    data class Result(val status: Status, val canRequestAds: Boolean, val error: String? = null)

    enum class Status {
        /** The user's location needs no consent. */
        NOT_REQUIRED,

        /** The user answered, now or in an earlier session. */
        OBTAINED,

        /** No answer this time (no network, form failed or closed, timeout). Stored consent may still allow ads. */
        ERROR,

        /** Ad-free user: consent isn't gathered for ads. */
        SKIPPED_AD_FREE,
    }

    private val _isGathering = AtomicBoolean(false)
    private val _isFormShowing = AtomicBoolean(false)

    /** True while consent info updates or the form is open. */
    internal val isGathering: Boolean get() = _isGathering.get()

    /**
     * True while the consent form is loading or on screen. A splash timeout must not close its screen while this is
     * true: the form would die before an answer is stored.
     */
    val isFormShowing: Boolean get() = _isFormShowing.get()

    // Main thread only
    private var requestId = 0
    private var host: WeakReference<Activity>? = null
    private var appContext: Context? = null
    private var backstop: Runnable? = null
    private val launchCallbacks = mutableListOf<Pair<WeakReference<Activity>, (Result) -> Unit>>()
    private val adRequestWaiters = mutableListOf<() -> Unit>()

    @Volatile
    private var formClosedByUser = false

    // The last consent info update failed (e.g. the app started offline): retried when the network is back
    @Volatile
    private var infoUpdateFailed = false

    /** Whether stored consent allows ad requests (UMP `canRequestAds()`). False for ad-free users. */
    fun canRequestAds(context: Context): Boolean =
        !config.isAdFree() && info(context).canRequestAds()

    /** Show a "Privacy settings" entry (calling [showPrivacyOptions]) when true. Known after [gatherOnLaunch]. */
    fun isPrivacyOptionsRequired(context: Context): Boolean =
        info(context).privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    /**
     * Refreshes consent info and shows the consent form if the user still has to answer. Call it on every launch from
     * the first screen, before the first ad. [onDone] runs once on the main thread, unless [activity] is gone by then.
     */
    fun gatherOnLaunch(activity: Activity, onDone: (Result) -> Unit) {
        runOnMain {
            if (!activity.isAlive) return@runOnMain
            if (config.isAdFree()) {
                AdLog.d("consent: ad-free user, not gathered")
                onDone(Result(Status.SKIPPED_AD_FREE, canRequestAds = false))
                return@runOnMain
            }
            formClosedByUser = false
            launchCallbacks += WeakReference(activity) to onDone
            gather(activity)
        }
    }

    /**
     * The check before every ad request. True when consent allows it; otherwise consent is gathered again on
     * [context]'s screen (showing the form if an answer is missing) and the answer is returned.
     */
    internal suspend fun awaitAllowed(context: Context): Boolean {
        if (config.isAdFree()) return false
        if (info(context).canRequestAds()) return true

        val activity = withContext(Dispatchers.Main.immediate) { context.findActivity() }
        if (activity == null || !activity.isAlive || formClosedByUser) {
            AdLog.d("consent: doesn't allow ad requests, not asking again now")
            return false
        }
        AdLog.i("consent: doesn't allow ad requests yet, gathering it again")
        val answered = CompletableDeferred<Unit>()
        withContext(Dispatchers.Main.immediate) {
            if (!activity.isAlive) {
                answered.complete(Unit)
            } else {
                adRequestWaiters += { answered.complete(Unit) }
                gather(activity)
            }
        }
        answered.await()
        return info(context).canRequestAds()
    }

    /** UMP's privacy options form, where the user can review or change consent. [onClosed] gets an error or null. */
    fun showPrivacyOptions(activity: Activity, onClosed: (error: String?) -> Unit) {
        runOnMain {
            if (!activity.isAlive) {
                onClosed("Activity is gone")
                return@runOnMain
            }
            UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError -> onClosed(formError?.message) }
        }
    }

    /** Debug only: forgets the stored consent, so the form shows again on the next launch. */
    fun resetForTesting(context: Context) = info(context).reset()

    /**
     * The network is back. When the launch update failed offline but stored consent allows ads, the missed update
     * runs now on [activity] (the form shows only if an answer is required, as at launch). When consent doesn't
     * allow ads, nothing runs here: the slots requesting again gather it on their screen ([awaitAllowed]).
     */
    internal fun onNetworkRestored(activity: Activity?) {
        if (!infoUpdateFailed || config.isAdFree()) return
        if (activity == null || !activity.isAlive) return
        if (!info(activity).canRequestAds()) return
        AdLog.i("consent: back online, running the consent update missed at launch")
        runOnMain { gather(activity) }
    }

    // ---- internals (main thread) ----

    private fun info(context: Context): ConsentInformation =
        UserMessagingPlatform.getConsentInformation(context.applicationContext)

    private fun gather(activity: Activity) {
        // A request running on a live screen answers this caller too
        if (isGathering && host?.get()?.isAlive == true) {
            AdLog.d("consent: request already running, waiting for its answer")
            return
        }
        val id = ++requestId
        _isGathering.set(true)
        _isFormShowing.set(false)
        host = WeakReference(activity)
        appContext = activity.applicationContext
        scheduleBackstop(id)

        val information = info(activity)
        information.requestConsentInfoUpdate(
            activity,
            requestParameters(activity),
            {
                infoUpdateFailed = false
                onInfoUpdated(id, activity, information)
            },
            { error ->
                AdLog.w("consent: info update failed ${error.errorCode}: ${error.message}")
                infoUpdateFailed = true
                finish(id, Status.ERROR, error.message)
            },
        )
    }

    private fun onInfoUpdated(id: Int, activity: Activity, information: ConsentInformation) {
        if (id != requestId) return
        when (information.consentStatus) {
            ConsentStatus.NOT_REQUIRED -> finish(id, Status.NOT_REQUIRED)
            ConsentStatus.OBTAINED -> finish(id, Status.OBTAINED)
            ConsentStatus.REQUIRED -> showForm(id, activity, information)
            else -> finish(id, Status.ERROR, "Consent status unknown after the update")
        }
    }

    private fun showForm(id: Int, activity: Activity, information: ConsentInformation) {
        if (!activity.isAlive) {
            finish(id, Status.ERROR, "Activity is gone, consent form not shown")
            return
        }
        _isFormShowing.set(true)
        scheduleBackstop(id) // the form gets its own wait
        AdLog.i("consent: required, showing the form")
        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError: FormError? ->
            if (information.consentStatus == ConsentStatus.OBTAINED) {
                // Also after "Do not consent": ads are then limited, but still carry a TC string
                finish(id, Status.OBTAINED)
            } else {
                // Without an error the user closed the form: ads don't bring it back until the next launch
                if (formError == null) formClosedByUser = true
                finish(id, Status.ERROR, formError?.message ?: "Consent form closed without an answer")
            }
        }
    }

    private fun finish(id: Int, status: Status, error: String? = null) {
        if (id != requestId || !isGathering) {
            AdLog.d("consent: ignoring the late answer of a finished request ($status)")
            return
        }
        cancelBackstop()
        _isFormShowing.set(false)
        _isGathering.set(false)
        host = null
        val context = appContext
        appContext = null
        val canRequest = context?.let { info(it).canRequestAds() } ?: false
        AdLog.i("consent: $status, canRequestAds=$canRequest${error?.let { ", error=$it" }.orEmpty()}")

        val result = Result(status, canRequest, error)
        val callbacks = launchCallbacks.toList()
        launchCallbacks.clear()
        callbacks.forEach { (activityRef, callback) ->
            if (activityRef.get()?.isAlive == true) callback(result)
        }
        val waiters = adRequestWaiters.toList()
        adRequestWaiters.clear()
        waiters.forEach { it() }
    }

    private fun scheduleBackstop(id: Int) {
        cancelBackstop()
        postBackstop(id, SystemClock.uptimeMillis(), BACKSTOP_MS)
    }

    private fun postBackstop(id: Int, startedAt: Long, delayMs: Long) {
        val check = Runnable { checkBackstop(id, startedAt) }
        backstop = check
        mainHandler.postDelayed(check, delayMs)
    }

    private fun checkBackstop(id: Int, startedAt: Long) {
        if (id != requestId || !isGathering) return
        val waited = SystemClock.uptimeMillis() - startedAt
        val activity = host?.get()
        val activityGone = activity == null || !activity.isAlive
        // The form is a dialog over its host: while it is on screen, the host window has no focus
        val formOnScreen = isFormShowing && !activityGone && activity?.hasWindowFocus() == false
        if (formOnScreen && waited < FORM_READING_LIMIT_MS) {
            postBackstop(id, startedAt, FORM_RECHECK_MS)
            return
        }
        val reason = when {
            !isFormShowing -> "Consent info update didn't answer in ${waited}ms"
            activityGone -> "Consent form's activity is gone"
            formOnScreen -> "Consent form left unanswered for ${waited}ms"
            else -> "Consent form didn't reach the screen in ${waited}ms"
        }
        AdLog.w("consent: $reason, giving up")
        if (!isFormShowing) infoUpdateFailed = true // the update itself never answered
        finish(id, Status.ERROR, reason)
    }

    private fun cancelBackstop() {
        backstop?.let { mainHandler.removeCallbacks(it) }
        backstop = null
    }

    private fun requestParameters(activity: Activity): ConsentRequestParameters {
        val builder = ConsentRequestParameters.Builder()
            .setTagForUnderAgeOfConsent(config.underAgeOfConsent)
            .setAdMobAppId(config.appId)
        if (config.consentDebugEea || config.testDeviceIds.isNotEmpty()) {
            val debug = ConsentDebugSettings.Builder(activity)
            config.testDeviceIds.forEach { debug.addTestDeviceHashedId(it) }
            if (config.consentDebugEea) {
                debug.setDebugGeography(ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA)
                debug.setForceTesting(true)
            }
            builder.setConsentDebugSettings(debug.build())
        }
        return builder.build()
    }

    private companion object {
        const val BACKSTOP_MS = 60_000L
        const val FORM_READING_LIMIT_MS = 300_000L
        const val FORM_RECHECK_MS = 5_000L
    }
}
