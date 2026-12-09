package com.fasosoft.vera.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.fasosoft.vera.R
import com.fasosoft.vera.ui.themeColor
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Compteur du lanceur Carbone sur 270° (maquette LanceurCarbone : 360 × 300 dp, centre à 180, 160) :
 * anneau, graduations en pointillés et repère rouge de la limite. Statique, redessiné quand la
 * vitesse change.
 */
class CompactGaugeView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    View(context, attrs) {
    private val track = stroke(R.attr.veraTrack)
    private val progress = stroke(R.attr.veraAccent)
    private val ticks = stroke(R.attr.veraTick)
    private val limit = stroke(R.attr.veraDanger).apply { strokeCap = Paint.Cap.ROUND }
    private val oval = RectF()
    private var speed = 0
    private var limitKmh: Int? = null
    private var cx = 0f
    private var cy = 0f

    fun setValues(speedKmh: Int?, limitKmh: Int?, alerting: Boolean) {
        speed = (speedKmh ?: 0).coerceIn(0, GaugeView.MAX_KMH)
        this.limitKmh = limitKmh?.coerceIn(0, GaugeView.MAX_KMH)
        progress.color = context.themeColor(if (alerting) R.attr.veraDanger else R.attr.veraAccent)
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val unit = min(w / DESIGN_WIDTH, h / DESIGN_HEIGHT)
        ticks.pathEffect = DashPathEffect(floatArrayOf(TICK_DASH * unit, TICK_GAP * unit), 0f)
    }

    override fun onDraw(canvas: Canvas) {
        val unit = min(width / DESIGN_WIDTH, height / DESIGN_HEIGHT)
        cx = width / 2f
        cy = CENTER_Y * unit
        track.strokeWidth = RING_WIDTH * unit
        progress.strokeWidth = RING_WIDTH * unit
        ticks.strokeWidth = TICK_WIDTH * unit
        limit.strokeWidth = LIMIT_WIDTH * unit
        arc(canvas, RING_RADIUS * unit, SWEEP, track)
        if (speed > 0) arc(canvas, RING_RADIUS * unit, SWEEP * speed / GaugeView.MAX_KMH, progress)
        arc(canvas, TICK_RADIUS * unit, SWEEP, ticks)
        limitKmh?.let {
            val angle = Math.toRadians((START + SWEEP * it / GaugeView.MAX_KMH).toDouble())
            val c = cos(angle).toFloat()
            val s = sin(angle).toFloat()
            canvas.drawLine(
                cx + c * LIMIT_FROM * unit,
                cy + s * LIMIT_FROM * unit,
                cx + c * LIMIT_TO * unit,
                cy + s * LIMIT_TO * unit,
                limit,
            )
        }
    }

    private fun arc(canvas: Canvas, radius: Float, sweep: Float, paint: Paint) {
        oval.set(cx - radius, cy - radius, cx + radius, cy + radius)
        canvas.drawArc(oval, START, sweep, false, paint)
    }

    private fun stroke(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        this.color = context.themeColor(color)
    }

    private companion object {
        const val DESIGN_WIDTH = 360f
        const val DESIGN_HEIGHT = 300f
        const val CENTER_Y = 160f
        const val START = 135f
        const val SWEEP = 270f
        const val RING_RADIUS = 130f
        const val RING_WIDTH = 14f
        const val TICK_RADIUS = 110f
        const val TICK_WIDTH = 8f
        const val TICK_DASH = 2f

        /** Pointillés de la maquette : 2 dp tracés, 24,6 dp d'écart, sur l'arc de rayon 110. */
        const val TICK_GAP = 24.6f
        const val LIMIT_FROM = 120f
        const val LIMIT_TO = 142f
        const val LIMIT_WIDTH = 4f
    }
}
