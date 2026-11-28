package com.adkit.internal

import android.util.Log

/** Logcat logs with the tag "AdKit", on only when [com.adkit.AdKitConfig.logging] is true. */
internal object AdLog {
    private const val TAG = "AdmobConsole_AdKit"

    @Volatile
    var enabled = false

    fun d(message: String) {
        if (enabled) Log.d(TAG, message)
    }

    fun i(message: String) {
        if (enabled) Log.i(TAG, message)
    }

    fun w(message: String, error: Throwable? = null) {
        if (enabled) Log.w(TAG, message, error)
    }

    fun e(message: String, error: Throwable? = null) {
        if (enabled) Log.e(TAG, message, error)
    }
}
