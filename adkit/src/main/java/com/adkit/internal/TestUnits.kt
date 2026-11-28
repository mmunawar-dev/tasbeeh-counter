package com.adkit.internal

import com.adkit.AdFormat
import com.adkit.placement.RewardedKind

/** Google's demo ad units. Used for every placement when [com.adkit.AdKitConfig.useTestUnits] is on. */
internal object TestUnits {
    const val BANNER_FIXED = "ca-app-pub-3940256099942544/6300978111"
    const val BANNER_ADAPTIVE = "ca-app-pub-3940256099942544/9214589741"
    const val BANNER_COLLAPSIBLE = "ca-app-pub-3940256099942544/2014213617"
    const val NATIVE = "ca-app-pub-3940256099942544/2247696110"
    const val NATIVE_VIDEO = "ca-app-pub-3940256099942544/1044960115"
    const val INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
    const val APP_OPEN = "ca-app-pub-3940256099942544/9257395921"
    const val REWARDED = "ca-app-pub-3940256099942544/5224354917"
    const val REWARDED_INTERSTITIAL = "ca-app-pub-3940256099942544/5354046379"

    fun inline(format: AdFormat): String = when {
        format.isCollapsible -> BANNER_COLLAPSIBLE
        format == AdFormat.BANNER_MEDIUM_RECTANGLE -> BANNER_FIXED
        format.isBanner -> BANNER_ADAPTIVE
        // The small layout has no media view: image ads only
        format == AdFormat.NATIVE_SMALL -> NATIVE
        format.isNative -> NATIVE_VIDEO
        else -> ""
    }

    fun rewarded(kind: RewardedKind) = when (kind) {
        RewardedKind.REWARDED -> REWARDED
        RewardedKind.REWARDED_INTERSTITIAL -> REWARDED_INTERSTITIAL
    }
}
