package com.fasosoft.vera.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.graphics.ColorUtils
import com.fasosoft.vera.R
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.themeColor
import kotlin.math.min

/**
 * Compteur du thème Synapse (v0.57) : arc de 270° (0 à 140 km/h) et anneau pointillé, d'après la
 * maquette « Synapse ». La vitesse elle-même est un texte posé au centre.
 */
class SynapseGaugeView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    View(context, attrs),
    SpeedDial {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val dotted = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val arc = RectF()

    override var speedKmh: Int = 0
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val radius = min(width, height) / 2f - context.dp(TRACK)
        arc.set(cx - radius, cy - radius, cx + radius, cy + radius)
        paint.strokeWidth = context.dp(TRACK)
        paint.color = ColorUtils.setAlphaComponent(context.themeColor(R.attr.veraTextSecondary), TRACK_ALPHA)
        canvas.drawArc(arc, START, SWEEP, false, paint)
        paint.color = context.themeColor(R.attr.veraAccent)
        canvas.drawArc(arc, START, SWEEP * speedKmh.coerceIn(0, MAX_KMH) / MAX_KMH, false, paint)
        val inner = radius - context.dp(INNER_GAP)
        arc.set(cx - inner, cy - inner, cx + inner, cy + inner)
        dotted.strokeWidth = context.dp(DOT)
        dotted.color = ColorUtils.setAlphaComponent(context.themeColor(R.attr.veraAccent), DOT_ALPHA)
        dotted.pathEffect = DashPathEffect(floatArrayOf(context.dp(DOT), context.dp(DOT_GAP)), 0f)
        canvas.drawArc(arc, START, SWEEP, false, dotted)
    }

    private companion object {
        const val START = 135f
        const val SWEEP = 270f
        const val MAX_KMH = 140
        const val TRACK = 11f
        const val TRACK_ALPHA = 56
        const val INNER_GAP = 16f
        const val DOT = 2f
        const val DOT_GAP = 9f
        const val DOT_ALPHA = 120
    }
}
