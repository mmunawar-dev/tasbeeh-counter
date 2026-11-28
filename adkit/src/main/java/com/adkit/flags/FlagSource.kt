package com.adkit.flags

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Where placements read their switches, formats, caps and ad unit ids. [FirebaseFlagSource] reads Firebase Remote
 * Config; [StaticFlagSource] is for tests and apps without Remote Config.
 *
 * Every getter returns [default] when the key is not set anywhere (neither in Remote Config nor in its XML defaults),
 * so a placement's own defaults apply.
 */
interface FlagSource {
    fun bool(key: String, default: Boolean = false): Boolean
    fun string(key: String, default: String = ""): String
    fun long(key: String, default: Long = 0): Long

    /** Waits for the first fetch (or [timeoutMs], then defaults are used). True when remote values are active. */
    suspend fun awaitReady(timeoutMs: Long = 3_000): Boolean

    /** Keys changed by a real-time update. Slots on screen whose keys changed request again. */
    val updates: Flow<Set<String>> get() = emptyFlow()

    /** The network is back: fetch again if the last fetch failed (e.g. the app started offline). */
    fun onNetworkRestored() {}
}

/** Fixed values, e.g. for tests or before Remote Config is set up. */
class StaticFlagSource(private val values: Map<String, Any> = emptyMap()) : FlagSource {
    override fun bool(key: String, default: Boolean) = values[key] as? Boolean ?: default
    override fun string(key: String, default: String) = values[key] as? String ?: default
    override fun long(key: String, default: Long) = (values[key] as? Number)?.toLong() ?: default
    override suspend fun awaitReady(timeoutMs: Long) = true
}
