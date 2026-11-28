package com.adkit

/**
 * What an inline slot shows, chosen by the placement's Remote Config **Long** `<key>_format` ([code]), so every banner
 * and native slot can change type without an app update.
 *
 * | code | format                      | what loads                                            |
 * |------|-----------------------------|-------------------------------------------------------|
 * | 0    | [OFF]                       | nothing, the slot collapses                           |
 * | 1    | [BANNER_ANCHORED]           | anchored adaptive banner (screen edge)                |
 * | 2    | [BANNER_INLINE_FIXED]       | inline adaptive banner with a max height              |
 * | 3    | [BANNER_INLINE_ADAPTIVE]    | inline adaptive banner, height chosen by Google       |
 * | 4    | [BANNER_LARGE_ANCHORED]     | large anchored adaptive banner                        |
 * | 5    | [BANNER_COLLAPSIBLE_BOTTOM] | collapsible banner anchored at the bottom             |
 * | 6    | [BANNER_COLLAPSIBLE_TOP]    | collapsible banner anchored at the top                |
 * | 7    | [NATIVE_SMALL]              | small native (icon, headline, body, CTA)              |
 * | 8    | [NATIVE_MEDIUM]             | medium native (media left, text right)                |
 * | 9    | [NATIVE_LARGE]              | large native (full-width media)                       |
 * | 10   | [BANNER_MEDIUM_RECTANGLE]   | 300x250 medium rectangle banner                       |
 *
 * Without a value (or with an unknown one) a slot shows its view's default: [DEFAULT_BANNER] in `AdSlotView` and
 * `BannerSlotView`, [DEFAULT_NATIVE] in `NativeSlotView`.
 */
enum class AdFormat(val code: Long, val family: Family) {
    OFF(0, Family.NONE),
    BANNER_ANCHORED(1, Family.BANNER),
    BANNER_INLINE_FIXED(2, Family.BANNER),
    BANNER_INLINE_ADAPTIVE(3, Family.BANNER),
    BANNER_LARGE_ANCHORED(4, Family.BANNER),
    BANNER_COLLAPSIBLE_BOTTOM(5, Family.BANNER),
    BANNER_COLLAPSIBLE_TOP(6, Family.BANNER),
    NATIVE_SMALL(7, Family.NATIVE),
    NATIVE_MEDIUM(8, Family.NATIVE),
    NATIVE_LARGE(9, Family.NATIVE),
    BANNER_MEDIUM_RECTANGLE(10, Family.BANNER);

    enum class Family { NONE, BANNER, NATIVE }

    val isBanner: Boolean get() = family == Family.BANNER
    val isNative: Boolean get() = family == Family.NATIVE
    val isCollapsible: Boolean get() = this == BANNER_COLLAPSIBLE_BOTTOM || this == BANNER_COLLAPSIBLE_TOP

    companion object {
        /** A banner slot's format when Remote Config has none: code 3, inline adaptive. */
        @JvmField val DEFAULT_BANNER = BANNER_INLINE_ADAPTIVE

        /** A native slot's format when Remote Config has none: code 8, native medium. */
        @JvmField val DEFAULT_NATIVE = NATIVE_MEDIUM

        /** The format with [code], or null for an unknown code. */
        @JvmStatic
        fun fromCode(code: Long): AdFormat? = entries.firstOrNull { it.code == code }
    }
}

/** Which formats a slot view shows; set by the view class. A code outside it falls back to [defaultFormat]. */
internal enum class SlotAccepts(val defaultFormat: AdFormat) {
    ANY(AdFormat.DEFAULT_BANNER),
    BANNER(AdFormat.DEFAULT_BANNER),
    NATIVE(AdFormat.DEFAULT_NATIVE);

    fun accepts(format: AdFormat): Boolean = when (this) {
        ANY -> true
        BANNER -> format.isBanner || format == AdFormat.OFF
        NATIVE -> format.isNative || format == AdFormat.OFF
    }
}
