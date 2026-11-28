package com.adkit.placement

/** What an inline slot does once its ad has been seen (impression). */
sealed interface ReloadPolicy {

    /**
     * The ad stays while the screen lives; the next time a slot of this placement attaches, a fresh ad is loaded
     * (the old one stays on screen until the new one lands, and comes back if the load fails).
     * An ad loaded but never seen is served at once, even offline.
     */
    data object FreshAfterImpression : ReloadPolicy

    /** The same ad is shown again every time; it is only replaced when it fails or the format changes. Good for lists. */
    data object ReuseShownAd : ReloadPolicy

    /**
     * [everySeconds] after the impression, a new ad is loaded **silently** while the screen is visible: the old ad
     * stays until the new one is ready, and stays for good if the reload fails (retried after the same time).
     * Turn off the ad unit's own refresh in the AdMob console when you use this.
     */
    data class Refresh(val everySeconds: Long) : ReloadPolicy {
        init {
            require(everySeconds >= 30) { "AdMob refresh must be 30 seconds or more" }
        }
    }
}
