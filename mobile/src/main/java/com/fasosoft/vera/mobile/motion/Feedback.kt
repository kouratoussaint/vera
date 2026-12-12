package com.fasosoft.vera.mobile.motion

import android.animation.ValueAnimator
import android.view.View
import android.view.animation.LinearInterpolator

/**
 * Retours de l'association (maquettes MobileEchec et MobileHorsPortee) : secousse quand ça n'a pas
 * marché, badge qui apparaît en grossissant un peu trop puis revient. Mouvement coupé : rien ne bouge.
 */
internal object Feedback {
    private const val SHAKE_BIG_DP = 8f
    private const val SHAKE_SMALL_DP = 5f

    /** Secousse : 0, −8, +8, −5, +5, 0 sur 500 ms. */
    private val SHAKE_DP = floatArrayOf(0f, -SHAKE_BIG_DP, SHAKE_BIG_DP, -SHAKE_SMALL_DP, SHAKE_SMALL_DP, 0f)
    private const val SHAKE_MS = 500L
    private const val POP_FROM = 0.6f
    private const val POP_OVER = 1.06f
    private const val POP_MS = 450L
    private const val POP_PEAK = 0.6f

    fun shake(view: View) {
        if (!Motion.enabled(view.context)) return
        val steps = FloatArray(SHAKE_DP.size) { view.dp(SHAKE_DP[it]) }
        val last = steps.size - 1
        ValueAnimator.ofFloat(0f, last.toFloat()).apply {
            duration = SHAKE_MS
            interpolator = LinearInterpolator()
            addUpdateListener { animator ->
                val x = animator.animatedValue as Float
                val i = x.toInt().coerceAtMost(last - 1)
                view.translationX = steps[i] + (steps[i + 1] - steps[i]) * (x - i)
            }
            start()
        }
    }

    /** Badge : 0,6 → 1,06 → 1, après [delay]. */
    fun pop(view: View, delay: Long = 0L) {
        if (!Motion.enabled(view.context)) return
        view.scaleX = POP_FROM
        view.scaleY = POP_FROM
        view.alpha = 0f
        val peak = (POP_MS * POP_PEAK).toLong()
        view.animate().scaleX(POP_OVER).scaleY(POP_OVER).alpha(1f).setStartDelay(delay).setDuration(peak)
            .setInterpolator(Motion.curve)
            .withEndAction {
                view.animate().scaleX(1f).scaleY(1f).setStartDelay(0L).setDuration(POP_MS - peak)
                    .setInterpolator(Motion.curve).start()
            }
            .start()
    }
}
