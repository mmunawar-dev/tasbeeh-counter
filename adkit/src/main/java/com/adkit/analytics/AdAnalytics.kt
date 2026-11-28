package com.adkit.analytics

import android.content.Context
import android.os.Bundle
import com.adkit.internal.AdLog
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.firebase.analytics.FirebaseAnalytics
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Where ad events go. Each event is named `<placement>_<action>` ([eventName]), e.g. `open_list_impression`, with the
 * params `placement`, `ad_format` and, when known, `screen`. Actions: `request`, `load`, `failed` (+ `error_code`),
 * `impression`, `click`, `shown`, `dismiss`, `show_failed` (+ `error_code`), `reward` (+ `amount`, `type`).
 * Impression-level revenue goes to [onPaid].
 *
 * Logcat keeps the module's own names ([REQUEST], [LOADED], …): `event adkit_impression [open_list/interstitial]`.
 */
interface AdAnalytics {
    /** [event] is already a valid Firebase name (see [eventName]). */
    fun log(event: String, params: Map<String, Any?>)

    /** The SDK's paid event (impression-level ad revenue). */
    fun onPaid(placementKey: String, format: String, adUnitId: String, value: AdValue) {}

    object None : AdAnalytics {
        override fun log(event: String, params: Map<String, Any?>) = Unit
    }

    companion object {
        const val REQUEST = "adkit_request"
        const val LOADED = "adkit_loaded"
        const val FAILED = "adkit_failed"
        const val IMPRESSION = "adkit_impression"
        const val CLICK = "adkit_click"
        const val SHOWN = "adkit_shown"
        const val DISMISSED = "adkit_dismissed"
        const val SHOW_FAILED = "adkit_show_failed"
        const val REWARD = "adkit_reward"

        // The action after "<placement>_" in the Firebase name
        private val ACTIONS = mapOf(
            REQUEST to "request",
            LOADED to "load",
            FAILED to "failed",
            IMPRESSION to "impression",
            CLICK to "click",
            SHOWN to "shown",
            DISMISSED to "dismiss",
            SHOW_FAILED to "show_failed",
            REWARD to "reward",
        )

        // Firebase: event names up to 40 characters, letters, digits and _ only, starting with a letter.
        // The placement part is cut to 28 so it is the same for every action, the longest ("show_failed") included.
        private const val MAX_EVENT_NAME = 40
        private const val MAX_ACTION = 11
        private const val MAX_BASE = MAX_EVENT_NAME - 1 - MAX_ACTION
        private val NOT_ALLOWED = Regex("[^a-z0-9]+")

        // Names Firebase rejects, plus ad_impression, kept for the revenue event (onPaid)
        private val RESERVED_PREFIXES = listOf("firebase_", "google_", "ga_")
        private val TAKEN_NAMES = setOf(
            "ad_activeview", "ad_click", "ad_exposure", "ad_impression", "ad_query", "ad_reward", "adunit_exposure",
            "app_background", "app_clear_data", "app_exception", "app_remove", "app_store_refund",
            "app_store_subscription_cancel", "app_store_subscription_convert", "app_store_subscription_renew",
            "app_update", "app_upgrade", "dynamic_link_app_open", "dynamic_link_app_update", "dynamic_link_first_open",
            "error", "first_open", "first_visit", "in_app_purchase", "notification_dismiss", "notification_foreground",
            "notification_open", "notification_receive", "os_update", "session_start", "session_start_with_rollout",
            "user_engagement",
        )

        // Placement key → its Firebase prefix, worked out once per placement
        private val bases = ConcurrentHashMap<String, String>()

        /**
         * The analytics name of [event] on [placementKey]: `<placement>_<action>`, e.g. `open_list_impression`,
         * `home_top_click`, `splash_app_open_dismiss`. Every event of one placement starts with the same prefix.
         *
         * Always a name Firebase accepts: a key with capitals, spaces or symbols is cleaned (`"Home Top!"` →
         * `home_top`), one longer than 28 characters is cut, and one that would give a reserved name gets an `ad_`
         * prefix. A key that had to change is logged once as a warning.
         */
        @JvmStatic
        fun eventName(placementKey: String, event: String): String {
            val action = ACTIONS[event]
                ?: clean(event.removePrefix("adkit_")).take(MAX_ACTION).trimEnd('_').ifEmpty { "event" }
            return bases.getOrPut(placementKey) { buildBase(placementKey) } + "_" + action
        }

        private fun buildBase(placementKey: String): String {
            var base = clean(placementKey)
            if (base.isEmpty() || base[0] !in 'a'..'z') base = "ad_$base"
            base = base.take(MAX_BASE).trimEnd('_')

            val reserved = RESERVED_PREFIXES.any { "${base}_".startsWith(it) } ||
                ACTIONS.values.any { "${base}_$it" in TAKEN_NAMES }
            if (reserved) base = "ad_$base".take(MAX_BASE).trimEnd('_')

            if (base != placementKey) {
                AdLog.w(
                    "analytics: placement \"$placementKey\" is sent to Firebase as ${base}_<action>, " +
                        "e.g. ${base}_impression (a-z, 0-9 and _ only, 40 characters max)"
                )
            }
            return base
        }

        private fun clean(text: String) = text.lowercase(Locale.ROOT).replace(NOT_ALLOWED, "_").trim('_')
    }
}

/**
 * Sends ad events to Firebase Analytics, and the paid event as the standard `ad_impression` event with
 * `value` / `currency`, so ad revenue shows up in Firebase and Google Analytics.
 *
 * @param enabled pass `!BuildConfig.DEBUG` to keep test traffic out of analytics.
 */
class FirebaseAdAnalytics(context: Context, private val enabled: Boolean = true) : AdAnalytics {

    private val analytics = FirebaseAnalytics.getInstance(context.applicationContext)

    override fun log(event: String, params: Map<String, Any?>) {
        if (!enabled) return
        runCatching { analytics.logEvent(event, params.toBundle()) }
            .onFailure { AdLog.w("analytics: $event not logged", it) }
    }

    override fun onPaid(placementKey: String, format: String, adUnitId: String, value: AdValue) {
        if (!enabled) return
        val params = Bundle().apply {
            putString(FirebaseAnalytics.Param.AD_PLATFORM, "admob")
            putString(FirebaseAnalytics.Param.AD_SOURCE, "admob")
            putString(FirebaseAnalytics.Param.AD_FORMAT, format)
            putString(FirebaseAnalytics.Param.AD_UNIT_NAME, placementKey)
            putDouble(FirebaseAnalytics.Param.VALUE, value.valueMicros / 1_000_000.0)
            putString(FirebaseAnalytics.Param.CURRENCY, value.currencyCode)
            putString("precision", value.precisionType.name)
            putString("ad_unit_id", adUnitId)
        }
        runCatching { analytics.logEvent(FirebaseAnalytics.Event.AD_IMPRESSION, params) }
            .onFailure { AdLog.w("analytics: ad_impression not logged", it) }
    }

    private fun Map<String, Any?>.toBundle() = Bundle().also { bundle ->
        forEach { (key, value) ->
            when (value) {
                null -> Unit
                is String -> bundle.putString(key, value.take(100))
                is Int -> bundle.putLong(key, value.toLong())
                is Long -> bundle.putLong(key, value)
                is Double -> bundle.putDouble(key, value)
                is Float -> bundle.putDouble(key, value.toDouble())
                is Boolean -> bundle.putString(key, value.toString())
                else -> bundle.putString(key, value.toString().take(100))
            }
        }
    }
}
