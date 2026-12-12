package com.fasosoft.vera.mobile.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.motion.Motion

/**
 * Courbe de consommation des derniers pleins (maquette MobileCarburant) : une ligne cyan de 2,5 dp,
 * qui se dessine de gauche à droite (0,9 s). Le plus haut en haut, avec une marge.
 */
class LineChart @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = STROKE_DP * resources.displayMetrics.density
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        color = ContextCompat.getColor(context, R.color.vm_accent)
    }
    private val path = Path()
    private val shown = Path()
    private val measure = PathMeasure()
    private var values: List<Double> = emptyList()
    private var progress = 1f

    fun show(points: List<Double>) {
        values = points
        if (!Motion.enabled(context)) {
            progress = 1f
            invalidate()
            return
        }
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = Motion.GAUGE_MS
            startDelay = DELAY_MS
            interpolator = Motion.curve
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (values.size < 2) return
        val pad = line.strokeWidth
        val low = values.min()
        val span = (values.max() - low).takeIf { it > 0 } ?: 1.0
        val stepX = (width - 2 * pad) / (values.size - 1)
        val usable = height - 2 * pad
        path.reset()
        values.forEachIndexed { index, value ->
            val x = pad + index * stepX
            val y = pad + usable * (1 - MARGIN - (1 - 2 * MARGIN) * ((value - low) / span)).toFloat()
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        measure.setPath(path, false)
        shown.reset()
        measure.getSegment(0f, measure.length * progress, shown, true)
        canvas.drawPath(shown, line)
    }

    private companion object {
        const val STROKE_DP = 2.5f
        const val MARGIN = 0.1
        const val DELAY_MS = 200L
    }
}
