package com.fasosoft.vera.mobile.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

/** Vibration légère sur les boutons principaux, et à la réussite (cadrage, « Sons »). */
internal object Haptics {
    fun tap(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    fun success(view: View) {
        val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(effect)
    }
}
