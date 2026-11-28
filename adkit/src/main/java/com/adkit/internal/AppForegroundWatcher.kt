package com.adkit.internal

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import java.lang.ref.WeakReference
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Knows whether the app is in the foreground and which activity is on top, so full-screen ads wait for the
 * foreground (never over another app) and the app open ad knows where to show.
 */
internal class AppForegroundWatcher(app: Application) : DefaultLifecycleObserver,
    Application.ActivityLifecycleCallbacks {

    fun interface Listener {
        /** The app came to the foreground. [isColdStart] is true the first time in this process. */
        fun onForeground(isColdStart: Boolean)
    }

    private val _isForeground = MutableStateFlow(false)
    val isForeground: StateFlow<Boolean> = _isForeground.asStateFlow()

    private var current: WeakReference<Activity>? = null
    private var hasStarted = false
    private val listeners = CopyOnWriteArrayList<Listener>()

    /** The activity on top, unless it is the SDK's own ad activity. */
    val currentActivity: Activity? get() = current?.get()?.takeIf { it.isAlive }

    init {
        app.registerActivityLifecycleCallbacks(this)
        runOnMain { ProcessLifecycleOwner.get().lifecycle.addObserver(this) }
    }

    fun addListener(listener: Listener) {
        listeners.addIfAbsent(listener)
    }

    suspend fun awaitForeground() {
        isForeground.first { it }
    }

    override fun onStart(owner: LifecycleOwner) {
        _isForeground.value = true
        val coldStart = !hasStarted
        hasStarted = true
        // Posted: the started activity's own callbacks (currentActivity) run after the process ON_START
        mainHandler.post { listeners.forEach { it.onForeground(coldStart) } }
    }

    override fun onStop(owner: LifecycleOwner) {
        _isForeground.value = false
    }

    override fun onActivityStarted(activity: Activity) = track(activity)
    override fun onActivityResumed(activity: Activity) = track(activity)

    override fun onActivityDestroyed(activity: Activity) {
        if (current?.get() === activity) current = null
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    private fun track(activity: Activity) {
        if (isAdActivity(activity)) return
        current = WeakReference(activity)
    }

    // The SDK shows full-screen ads in its own activity; it must never become the host of another ad
    private fun isAdActivity(activity: Activity) =
        activity.javaClass.name.startsWith("com.google.android.libraries.ads.mobile.sdk") ||
            activity.javaClass.name.startsWith("com.google.android.gms.ads")
}
