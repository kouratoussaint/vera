package com.fasosoft.vera.ui.views

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import com.fasosoft.vera.R
import com.fasosoft.vera.ui.Motion
import com.fasosoft.vera.ui.themeColor
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Compteur de Carbone sur 270° (maquette : 440 dp) : cercle extérieur, anneau, graduations et
 * repère rouge de la limite. Échelle de 0 à [MAX_KMH]. Dessin statique, redessiné quand la
 * vitesse change.
 */
class GaugeView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val outer = stroke(R.attr.veraTrack, OUTER_WIDTH)
    private val track = stroke(R.attr.veraTrack, RING_WIDTH)
    private val progress = stroke(R.attr.veraAccent, RING_WIDTH)
    private val tick = stroke(R.attr.veraTick, TICK_WIDTH)
    private val limit = stroke(R.attr.veraDanger, LIMIT_WIDTH).apply { strokeCap = Paint.Cap.ROUND }
    private val oval = RectF()
    private var cx = 0f
    private var cy = 0f

    private var speed = 0f
    private var glide: ValueAnimator? = null
    private var limitKmh: Int? = null

    fun setValues(speedKmh: Int?, limitKmh: Int?, alerting: Boolean) {
        val target = (speedKmh ?: 0).coerceIn(0, MAX_KMH).toFloat()
        glideTo(target)
        this.limitKmh = limitKmh?.coerceIn(0, MAX_KMH)
        progress.color = context.themeColor(if (alerting) R.attr.veraDanger else R.attr.veraAccent)
        invalidate()
    }

    /** L'arc glisse vers la nouvelle vitesse en 300 ms au lieu de sauter (v0.16). */
    private fun glideTo(target: Float) {
        if (target == speed && glide == null) return
        glide?.cancel()
        if (!Motion.enabled() || !isAttachedToWindow) {
            glide = null
            speed = target
            return
        }
        glide = ValueAnimator.ofFloat(speed, target).apply {
            duration = GLIDE_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                speed = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val unit = min(width, height) / DESIGN_SIZE
        cx = width / 2f
        cy = height / 2f
        listOf(outer, track, progress, tick, limit).forEach { it.strokeWidth = it.strokeMiter * unit }
        canvas.drawCircle(cx, cy, OUTER_RADIUS * unit, outer)
        oval.set(cx - RING_RADIUS * unit, cy - RING_RADIUS * unit, cx + RING_RADIUS * unit, cy + RING_RADIUS * unit)
        canvas.drawArc(oval, START, SWEEP, false, track)
        if (speed > 0) canvas.drawArc(oval, START, SWEEP * speed / MAX_KMH, false, progress)
        for (i in 0..TICKS) {
            val angle = Math.toRadians((START + i * SWEEP / TICKS).toDouble())
            line(
                canvas,
                angle,
                (TICK_RADIUS - TICK_LENGTH / 2) * unit,
                (TICK_RADIUS + TICK_LENGTH / 2) * unit,
                tick,
            )
        }
        limitKmh?.let {
            val angle = Math.toRadians((START + SWEEP * it / MAX_KMH).toDouble())
            line(canvas, angle, LIMIT_FROM * unit, LIMIT_TO * unit, limit)
        }
    }

    /** Trait radial, de [from] à [to] pixels du centre. */
    private fun line(canvas: Canvas, angle: Double, from: Float, to: Float, paint: Paint) {
        val c = cos(angle).toFloat()
        val s = sin(angle).toFloat()
        canvas.drawLine(cx + c * from, cy + s * from, cx + c * to, cy + s * to, paint)
    }

    /** Le trait de la maquette est gardé dans `strokeMiter` puis mis à l'échelle au dessin. */
    private fun stroke(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        this.color = context.themeColor(color)
        strokeMiter = width
    }

    companion object {
        const val MAX_KMH = 200
        private const val GLIDE_MS = 300L
        private const val DESIGN_SIZE = 440f
        private const val START = 135f
        private const val SWEEP = 270f
        private const val OUTER_RADIUS = 196f
        private const val OUTER_WIDTH = 2f
        private const val RING_RADIUS = 180f
        private const val RING_WIDTH = 18f
        private const val TICK_RADIUS = 152f
        private const val TICK_LENGTH = 10f
        private const val TICK_WIDTH = 2f
        private const val TICKS = 20
        private const val LIMIT_FROM = 164f
        private const val LIMIT_TO = 192f
        private const val LIMIT_WIDTH = 5f
    }
}
