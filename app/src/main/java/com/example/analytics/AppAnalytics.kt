package com.example.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics

/**
 * Centralized Firebase Analytics helper for screen `onResume` and navigation/action click events.
 */
object AppAnalytics {

    fun logEvent(context: Context, eventName: String, params: Bundle? = null) {
        FirebaseAnalytics.getInstance(context.applicationContext).logEvent(eventName, params)
    }

    fun logScreenResume(context: Context, screenName: String) {
        logEvent(context, "${screenName}_onresume")
    }

    fun logClick(context: Context, actionName: String) {
        logEvent(context, "${actionName}_click")
    }
}
