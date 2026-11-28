package com.adkit.internal

import android.app.Application
import com.adkit.AdKitConfig
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.common.AgeRestrictedTreatment
import com.google.android.libraries.ads.mobile.sdk.common.RequestConfiguration
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Starts the Google Mobile Ads SDK once, on the first ad request that consent allows (never at app launch, and
 * never without consent). Concurrent callers share the same start.
 */
internal class SdkStarter(
    private val app: Application,
    private val config: AdKitConfig,
    private val scope: CoroutineScope,
) {
    @Volatile
    var isStarted = false
        private set

    private var start: Deferred<Unit>? = null

    suspend fun ensureStarted() {
        if (isStarted) return
        val job = synchronized(this) {
            start ?: scope.async(Dispatchers.IO) { initialize() }.also { start = it }
        }
        // Not cancelled with the caller: the start runs in the module's scope and is awaited by the next caller
        job.await()
    }

    private suspend fun initialize() {
        require(config.appId.isNotBlank()) { "AdKitConfig.appId is empty" }
        AdLog.i("SDK: initializing (testUnits=${config.useTestUnits})")

        val requestConfiguration = RequestConfiguration.Builder()
            .setTestDeviceIds(config.testDeviceIds)
            .apply {
                // Users under the age of consent (EEA) get the teen treatment
                if (config.underAgeOfConsent) setAgeRestrictedTreatment(AgeRestrictedTreatment.TEEN)
            }
            .build()

        val initializationConfig = InitializationConfig.Builder(config.appId)
            .setRequestConfiguration(requestConfiguration)
            .build()

        suspendCancellableCoroutine { continuation ->
            MobileAds.initialize(app, initializationConfig) {
                AdLog.i("SDK: initialized")
                isStarted = true
                if (continuation.isActive) continuation.resume(Unit)
            }
        }
    }
}
