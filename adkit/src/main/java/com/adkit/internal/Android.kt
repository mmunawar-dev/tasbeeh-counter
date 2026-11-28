package com.adkit.internal

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import kotlinx.coroutines.delay

internal val mainHandler by lazy { Handler(Looper.getMainLooper()) }

internal val isMainThread: Boolean get() = Looper.myLooper() == Looper.getMainLooper()

internal fun runOnMain(block: () -> Unit) {
    if (isMainThread) block() else mainHandler.post(block)
}

internal val Activity.isAlive: Boolean get() = !isFinishing && !isDestroyed

/** Views and fragments can hand over a themed wrapper around their activity. */
internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** True when the device has a validated internet connection. */
internal fun Context.isOnline(): Boolean {
    val cm = applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

internal fun View.detachFromParent() {
    (parent as? ViewGroup)?.let { runCatching { it.removeView(this) } }
}

/** Waits up to [timeoutMs] for the activity's window to take focus again (after a dialog or the app returns). */
internal suspend fun Activity.awaitWindowFocus(timeoutMs: Long = 2_000) {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (!window.decorView.hasWindowFocus() && isAlive && System.currentTimeMillis() < deadline) delay(50)
}
