package com.adkit.ui

import android.app.Activity
import android.app.Dialog
import android.os.SystemClock
import com.adkit.R
import com.adkit.internal.AdLog
import com.adkit.internal.isAlive
import kotlinx.coroutines.delay

/**
 * The "Loading ad…" dialog shown before a full-screen ad ([com.adkit.placement.LoadingDialog]).
 * Its look is `res/layout/adkit_dialog_loading.xml` and the string `adkit_loading_ad`: add your own with the same
 * names in the app to restyle it.
 */
internal class LoadingAdDialog private constructor(private val dialog: Dialog) {

    private val shownAtMs = SystemClock.elapsedRealtime()

    /** Dismisses once it has been on screen for its minimum time, so it never just flashes. */
    suspend fun dismissAfterMinimum() {
        val leftMs = MIN_SHOWN_MS - (SystemClock.elapsedRealtime() - shownAtMs)
        if (leftMs > 0) delay(leftMs)
        dismiss()
    }

    fun dismiss() {
        runCatching { if (dialog.isShowing) dialog.dismiss() }
            .onFailure { AdLog.w("loading dialog: dismiss failed", it) }
    }

    companion object {
        private const val MIN_SHOWN_MS = 800L

        fun show(activity: Activity): LoadingAdDialog? {
            if (!activity.isAlive) return null
            return runCatching {
                val dialog = Dialog(activity, R.style.AdKit_LoadingDialog).apply {
                    setContentView(R.layout.adkit_dialog_loading)
                    setCancelable(false)
                    setCanceledOnTouchOutside(false)
                }
                dialog.show()
                LoadingAdDialog(dialog)
            }.onFailure { AdLog.w("loading dialog: not shown", it) }.getOrNull()
        }
    }
}
