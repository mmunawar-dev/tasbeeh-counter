package com.adkit.slot

import com.adkit.AdFormat

/** State of one inline slot (one placement + instance). */
sealed interface SlotState {

    /** Nothing requested yet, or the slot was released. */
    data object Idle : SlotState

    /** A request is running; the slot shows its shimmer. */
    data class Loading(val format: AdFormat) : SlotState

    /** An ad is ready and shown, not yet seen. */
    class Ready internal constructor(internal val ad: InlineAd) : SlotState {
        val format: AdFormat get() = ad.spec.format
        override fun toString() = "Ready($format)"
    }

    /** The ad on screen has had its impression. */
    class Seen internal constructor(internal val ad: InlineAd) : SlotState {
        val format: AdFormat get() = ad.spec.format
        override fun toString() = "Seen($format)"
    }

    /** No ad; the slot is collapsed (GONE). */
    data class Unavailable(val reason: UnavailableReason) : SlotState
}

enum class UnavailableReason {
    /** [com.adkit.AdKitConfig.isAdFree] returned true (premium). */
    AD_FREE,

    /** The placement's flag is off, or its format is 0 (OFF). */
    DISABLED,

    /** No ad unit id for the format (Remote Config key and default both empty). */
    NO_UNIT_ID,

    /** No internet and nothing cached. */
    OFFLINE,

    /** Consent doesn't allow ad requests. */
    NO_CONSENT,

    /** The request failed (no fill, network error…) and nothing cached could stand in. */
    FAILED,
}
