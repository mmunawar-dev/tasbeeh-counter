package com.adkit.gate

import com.adkit.AdFormat
import com.adkit.AdKitConfig
import com.adkit.SlotAccepts
import com.adkit.internal.AdLog
import com.adkit.internal.TestUnits
import com.adkit.placement.AdPlacement
import com.adkit.slot.UnavailableReason

/**
 * The decisions every request starts with, in this order:
 * 1. ad-free → [UnavailableReason.AD_FREE] (no consent prompt, no cached ad);
 * 2. format 0 (inline) or `<key>_enabled = false` (full-screen) → [UnavailableReason.DISABLED];
 * 3. ad unit id → [UnavailableReason.NO_UNIT_ID].
 * Cache, internet, consent and SDK start follow in the slot and full-screen engines.
 *
 * Ad-free and the flag come before the cache, so a user who just bought premium, or a placement switched off in
 * Remote Config, never gets a cached ad.
 */
internal class AdGate(private val config: AdKitConfig) {

    sealed interface Decision {
        data class Go(val format: AdFormat, val unitId: String) : Decision
        data class Blocked(val reason: UnavailableReason) : Decision
    }

    val isAdFree: Boolean get() = runCatching { config.isAdFree() }.getOrDefault(false)

    /** The format an inline placement shows in a slot that accepts [accepts]. */
    fun resolveFormat(placement: AdPlacement.Inline, accepts: SlotAccepts): AdFormat {
        val fallback = accepts.defaultFormat
        val code = config.flags.long(placement.formatKey, fallback.code)
        val format = AdFormat.fromCode(code) ?: fallback.also {
            AdLog.w("${placement.key}: unknown format code $code, using $it")
        }
        if (accepts.accepts(format)) return format
        AdLog.w("${placement.key}: $format doesn't fit this slot view, using $fallback")
        return fallback
    }

    fun checkInline(placement: AdPlacement.Inline, accepts: SlotAccepts): Decision {
        if (isAdFree) return Decision.Blocked(UnavailableReason.AD_FREE)
        val format = resolveFormat(placement, accepts)
        if (format == AdFormat.OFF) return Decision.Blocked(UnavailableReason.DISABLED)
        val unitId = when {
            config.useTestUnits -> TestUnits.inline(format)
            format.isBanner -> unitId(placement.bannerIdKey, AdPlacement.BANNER_ID)
            else -> unitId(placement.nativeIdKey, AdPlacement.NATIVE_ID)
        }
        if (unitId.isBlank()) return Decision.Blocked(UnavailableReason.NO_UNIT_ID)
        return Decision.Go(format, unitId)
    }

    /** Ad-free, `<key>_enabled` and the ad unit of a full-screen placement. */
    fun checkFullScreen(placement: AdPlacement, testUnit: String, sharedIdKey: String): Decision {
        if (isAdFree) return Decision.Blocked(UnavailableReason.AD_FREE)
        if (!config.flags.bool(placement.enabledKey, true)) return Decision.Blocked(UnavailableReason.DISABLED)
        val unitId = if (config.useTestUnits) testUnit else unitId(placement.idKey, sharedIdKey)
        if (unitId.isBlank()) return Decision.Blocked(UnavailableReason.NO_UNIT_ID)
        return Decision.Go(AdFormat.OFF, unitId)
    }

    /** Keys whose Remote Config change makes a slot of [placement] on screen request again. */
    fun keysOf(placement: AdPlacement.Inline): Set<String> = setOf(
        placement.formatKey, placement.bannerIdKey, placement.nativeIdKey, AdPlacement.BANNER_ID, AdPlacement.NATIVE_ID,
    )

    // The placement's own ad unit, else the shared one of its format
    private fun unitId(ownKey: String, sharedKey: String): String =
        config.flags.string(ownKey, "").ifBlank { config.flags.string(sharedKey, "") }
}
