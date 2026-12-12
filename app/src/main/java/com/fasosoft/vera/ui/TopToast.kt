package com.fasosoft.vera.ui

import android.view.View
import android.widget.TextView

/**
 * Message de confirmation en haut de l'écran (v0.69, maquette 11) : il descend en apparaissant,
 * reste un instant, puis part en glissant vers la droite (2,6 s en tout). Sans animations
 * d'Android, il s'affiche puis disparaît simplement.
 */
internal class TopToast(private val view: View, private val text: TextView) {
    private val hide = Runnable { leave() }

    fun show(message: String) {
        view.removeCallbacks(hide)
        view.animate().cancel()
        text.text = message
        view.announceForAccessibility(message)
        view.visibility = View.VISIBLE
        view.translationX = 0f
        if (Motion.enabled()) {
            view.alpha = 0f
            view.translationY = -view.resources.displayMetrics.density * DROP_DP
            view.animate().alpha(1f).translationY(0f).setDuration(IN_MS).start()
        } else {
            view.alpha = 1f
            view.translationY = 0f
        }
        view.postDelayed(hide, IN_MS + HOLD_MS)
    }

    private fun leave() {
        if (!Motion.enabled()) {
            view.visibility = View.GONE
            return
        }
        val distance = view.resources.displayMetrics.density * SLIDE_DP
        view.animate().alpha(0f).translationX(distance).setDuration(OUT_MS).withEndAction {
            view.visibility = View.GONE
        }.start()
    }

    private companion object {
        const val IN_MS = 300L
        const val HOLD_MS = 1_900L
        const val OUT_MS = 400L
        const val DROP_DP = 40f
        const val SLIDE_DP = 160f
    }
}
