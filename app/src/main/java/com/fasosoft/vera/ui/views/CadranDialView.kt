package com.fasosoft.vera.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.core.graphics.ColorUtils
import com.fasosoft.vera.R
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.themeColor
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Cadran du thème Cadran (v0.51, ADR 0032) : disque, double anneau, graduations et arc de vitesse
 * sur 270° (0 à 140 km/h), d'après la maquette noir et or. Redessiné quand la vitesse change.
 */
class CadranDialView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    View(context, attrs),
    SpeedDial {
    private val accent = context.themeColor(R.attr.veraAccent)
    private val disc = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val arc = RectF()

    override var speedKmh: Int = 0
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        disc.shader = RadialGradient(
            w / 2f,
            h * GLOW_Y,
            min(w, h) * GLOW_RADIUS,
            context.themeColor(R.attr.veraSurface),
            context.themeColor(R.attr.veraBackground),
            Shader.TileMode.CLAMP,
        )
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val radius = min(width, height) / 2f - context.dp(HALO)
        canvas.drawCircle(cx, cy, radius, disc)
        circle(canvas, radius + context.dp(HALO) / 2, HALO_ALPHA, THIN)
        circle(canvas, radius, RING_ALPHA, RING)
        val inner = radius - context.dp(TRACK_INSET)
        arc.set(cx - inner, cy - inner, cx + inner, cy + inner)
        stroke.strokeWidth = context.dp(TRACK)
        stroke.color = ColorUtils.setAlphaComponent(context.themeColor(R.attr.veraText), TRACK_ALPHA)
        canvas.drawArc(arc, START, SWEEP, false, stroke)
        stroke.color = accent
        canvas.drawArc(arc, START, SWEEP * speedKmh.coerceIn(0, MAX_KMH) / MAX_KMH, false, stroke)
        stroke.strokeWidth = context.dp(TICK_WIDTH)
        stroke.color = ColorUtils.setAlphaComponent(context.themeColor(R.attr.veraTextSecondary), TICK_ALPHA)
        for (step in 0..TICKS) {
            val angle = Math.toRadians((START + SWEEP * step / TICKS).toDouble())
            val outer = inner - context.dp(TICK_GAP)
            val tip = outer - context.dp(TICK_LENGTH)
            canvas.drawLine(
                cx + outer * cos(angle).toFloat(),
                cy + outer * sin(angle).toFloat(),
                cx + tip * cos(angle).toFloat(),
                cy + tip * sin(angle).toFloat(),
                stroke,
            )
        }
    }

    private fun circle(canvas: Canvas, radius: Float, alpha: Int, widthDp: Float) {
        stroke.color = ColorUtils.setAlphaComponent(accent, alpha)
        stroke.strokeWidth = context.dp(widthDp)
        canvas.drawCircle(width / 2f, height / 2f, radius, stroke)
    }

    private companion object {
        const val START = 135f
        const val SWEEP = 270f
        const val MAX_KMH = 140
        const val TICKS = 10
        const val HALO = 14f
        const val HALO_ALPHA = 56
        const val RING_ALPHA = 140
        const val THIN = 2f
        const val RING = 3f
        const val TRACK = 10f
        const val TRACK_ALPHA = 26
        const val TRACK_INSET = 16f
        const val TICK_WIDTH = 2f
        const val TICK_ALPHA = 150
        const val TICK_GAP = 18f
        const val TICK_LENGTH = 10f
        const val GLOW_Y = 0.35f
        const val GLOW_RADIUS = 0.6f
    }
}
