package com.fasosoft.vera.mobile.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.motion.Motion

/** Anneau du score de santé (0 à 100), qui se remplit depuis zéro (1,1 s). */
class HealthRing @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val stroke = STROKE_DP * resources.displayMetrics.density
    private val track = paint(R.color.vm_track)
    private val arc = paint(R.color.vm_positive)
    private val box = RectF()
    private var shown = 0f

    /** Affiche [score] sur 100 en [color], en le remplissant si le mouvement est permis. */
    fun show(score: Int, @ColorRes color: Int = R.color.vm_positive) {
        arc.color = ContextCompat.getColor(context, color)
        val target = score.coerceIn(0, FULL) / FULL.toFloat()
        if (!Motion.enabled(context)) {
            shown = target
            invalidate()
            return
        }
        ValueAnimator.ofFloat(0f, target).apply {
            startDelay = DELAY_MS
            duration = Motion.COUNT_MS
            interpolator = Motion.curve
            addUpdateListener {
                shown = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val half = stroke / 2
        box.set(half, half, width - half, height - half)
        canvas.drawArc(box, 0f, FULL_TURN, false, track)
        canvas.drawArc(box, START, FULL_TURN * shown, false, arc)
    }

    private fun paint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
        this.color = ContextCompat.getColor(context, color)
    }

    private companion object {
        const val STROKE_DP = 6f
        const val FULL = 100
        const val FULL_TURN = 360f
        const val START = -90f
        const val DELAY_MS = 350L
    }
}
