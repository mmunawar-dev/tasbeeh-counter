package com.adkit.flags

import androidx.annotation.XmlRes
import com.adkit.internal.AdLog
import com.google.firebase.remoteconfig.ConfigUpdate
import com.google.firebase.remoteconfig.ConfigUpdateListener
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigException
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withTimeoutOrNull

/**
 * [FlagSource] backed by Firebase Remote Config:
 * - XML defaults ([defaultsXml]) and `fetchAndActivate()` as soon as it is created (Firebase starts before
 *   `Application.onCreate`, so create it there);
 * - real-time updates (`addOnConfigUpdateListener` → `activate()`), forwarded to [updates];
 * - minimum fetch interval [minFetchIntervalSeconds]: pass 0 in debug, 3600 (1 h) in release.
 *
 * Use [awaitReady] on the splash before the first ad, so a cold start doesn't read stale defaults.
 */
class FirebaseFlagSource(
    @XmlRes defaultsXml: Int? = null,
    minFetchIntervalSeconds: Long = 3_600,
    realtimeUpdates: Boolean = true,
) : FlagSource {

    private val remoteConfig = FirebaseRemoteConfig.getInstance()
    private val firstFetch = CompletableDeferred<Boolean>()
    private val _updates = MutableSharedFlow<Set<String>>(extraBufferCapacity = 8)

    // The last fetch failed (offline launch): fetched again when the network is back
    @Volatile
    private var lastFetchFailed = false

    override val updates: Flow<Set<String>> = _updates.asSharedFlow()

    /** True once the first fetch has finished (successfully or not). */
    val isReady: Boolean get() = firstFetch.isCompleted

    init {
        remoteConfig.setConfigSettingsAsync(
            FirebaseRemoteConfigSettings.Builder()
                .setMinimumFetchIntervalInSeconds(minFetchIntervalSeconds)
                .build()
        )
        defaultsXml?.let { remoteConfig.setDefaultsAsync(it) }

        fetch()

        if (realtimeUpdates) {
            remoteConfig.addOnConfigUpdateListener(object : ConfigUpdateListener {
                override fun onUpdate(configUpdate: ConfigUpdate) {
                    val keys = configUpdate.updatedKeys
                    remoteConfig.activate().addOnCompleteListener {
                        AdLog.d("RemoteConfig: real-time update activated, keys=$keys")
                        _updates.tryEmit(keys)
                    }
                }

                override fun onError(error: FirebaseRemoteConfigException) {
                    AdLog.w("RemoteConfig: real-time updates error ${error.code}", error)
                }
            })
        }
    }

    override fun bool(key: String, default: Boolean): Boolean =
        valueOrNull(key)?.let { runCatching { it.asBoolean() }.getOrNull() } ?: default

    override fun string(key: String, default: String): String =
        valueOrNull(key)?.asString()?.trim() ?: default

    override fun long(key: String, default: Long): Long =
        valueOrNull(key)?.let { value ->
            // asLong() gives 0 for text it can't parse, which would read as "off"
            value.asString().trim().toLongOrNull() ?: value.asString().trim().toDoubleOrNull()?.toLong()
        } ?: default

    override suspend fun awaitReady(timeoutMs: Long): Boolean =
        withTimeoutOrNull(timeoutMs) { firstFetch.await() } ?: false

    override fun onNetworkRestored() {
        if (lastFetchFailed) {
            AdLog.d("RemoteConfig: back online after a failed fetch, fetching again")
            fetch()
        }
    }

    private fun fetch() {
        remoteConfig.fetchAndActivate().addOnCompleteListener { task ->
            lastFetchFailed = !task.isSuccessful
            if (task.isSuccessful) {
                val activated = task.result == true
                AdLog.d("RemoteConfig: fetched, activated=$activated")
                // A later fetch (after a failed one) tells slots on screen to read their keys again
                if (activated && firstFetch.isCompleted) _updates.tryEmit(remoteConfig.all.keys)
            } else {
                AdLog.w("RemoteConfig: fetch failed, using the last activated values or defaults", task.exception)
            }
            // The splash waits for the first answer, success or not
            firstFetch.complete(task.isSuccessful)
        }
    }

    // Null when the key is set neither remotely nor in the XML defaults, so the caller's default applies
    private fun valueOrNull(key: String) =
        remoteConfig.getValue(key).takeIf { it.source != FirebaseRemoteConfig.VALUE_SOURCE_STATIC }
}
