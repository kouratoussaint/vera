package com.fasosoft.vera.mobile.ui

import android.view.View
import android.widget.TextView
import com.fasosoft.vera.mobile.motion.Motion

/**
 * Messages de confirmation, en haut de l'écran (cadrage, « Mouvement ») : le message tombe de
 * 28 dp, reste environ 2 s, puis part **en glissant vers la droite**, jamais en fondu.
 * [view] est la pastille du message, [text] son texte.
 */
internal class Toaster(private val view: View, private val text: TextView) {
    private val hide = Runnable { leave() }

    fun show(message: CharSequence) {
        view.removeCallbacks(hide)
        view.animate().cancel()
        text.text = message
        view.visibility = View.VISIBLE
        view.translationX = 0f
        val moving = Motion.enabled(view.context)
        view.translationY = if (moving) -dp(DROP_DP) else 0f
        view.alpha = if (moving) 0f else 1f
        view.animate().translationY(0f).alpha(1f).setDuration(Motion.ms(view.context, ENTER_MS))
            .setInterpolator(Motion.curve).start()
        view.postDelayed(hide, ENTER_MS + STAY_MS)
    }

    private fun leave() {
        val distance = (view.rootView.width + view.width).toFloat()
        view.animate().translationX(distance).setDuration(Motion.ms(view.context, LEAVE_MS))
            .setInterpolator(Motion.curve)
            .withEndAction { view.visibility = View.GONE }
            .start()
    }

    private fun dp(value: Float) = value * view.resources.displayMetrics.density

    private companion object {
        const val DROP_DP = 28f
        const val ENTER_MS = 310L
        const val STAY_MS = 1870L
        const val LEAVE_MS = 420L
    }
}
