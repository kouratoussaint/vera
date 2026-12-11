package com.fasosoft.vera.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.fasosoft.vera.R
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.ui.themeFont
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Compteur à aiguille du thème Course (v0.51, ADR 0032) : 0 à 240 km/h sur 270°, arc rouge
 * jusqu'à la vitesse, graduations tous les 10 et chiffres tous les 20, aiguille et moyeu.
 */
class CourseGaugeView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    View(context, attrs),
    SpeedDial {
    private val accent = context.themeColor(R.attr.veraAccent)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = context.themeFont(R.attr.veraFontNumbers)
        color = context.themeColor(R.attr.veraText)
        textSize = context.dp(LABEL_SP)
    }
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
        val radius = min(width, height) / 2f
        fill.color = context.themeColor(R.attr.veraSurface)
        canvas.drawCircle(cx, cy, radius, fill)
        stroke.color = context.themeColor(R.attr.veraOutline)
        stroke.strokeWidth = context.dp(BORDER)
        canvas.drawCircle(cx, cy, radius - context.dp(BORDER), stroke)
        val band = radius - context.dp(BAND_INSET)
        arc.set(cx - band, cy - band, cx + band, cy + band)
        stroke.strokeWidth = context.dp(BAND)
        stroke.strokeCap = Paint.Cap.BUTT
        stroke.color = context.themeColor(R.attr.veraTrack)
        canvas.drawArc(arc, START, SWEEP, false, stroke)
        stroke.color = accent
        canvas.drawArc(arc, START, angleOf(speedKmh) - START, false, stroke)
        stroke.strokeCap = Paint.Cap.ROUND
        ticks(canvas, cx, cy, radius)
        stroke.color = accent
        stroke.strokeWidth = context.dp(NEEDLE)
        val needle = Math.toRadians(angleOf(speedKmh).toDouble())
        val tip = radius - context.dp(NEEDLE_INSET)
        canvas.drawLine(cx, cy, cx + tip * cos(needle).toFloat(), cy + tip * sin(needle).toFloat(), stroke)
        fill.color = context.themeColor(R.attr.veraBackground)
        canvas.drawCircle(cx, cy, radius * HUB, fill)
        stroke.color = context.themeColor(R.attr.veraOutline)
        stroke.strokeWidth = context.dp(BORDER)
        canvas.drawCircle(cx, cy, radius * HUB, stroke)
    }

    private fun ticks(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
        for (kmh in 0..MAX_KMH step MINOR) {
            val major = kmh % MAJOR == 0
            val angle = Math.toRadians(angleOf(kmh).toDouble())
            val outer = radius - context.dp(TICK_INSET)
            val inner = outer - context.dp(if (major) MAJOR_LENGTH else MINOR_LENGTH)
            stroke.color = context.themeColor(if (major) R.attr.veraText else R.attr.veraTextSecondary)
            stroke.strokeWidth = context.dp(if (major) MAJOR_WIDTH else MINOR_WIDTH)
            val c = cos(angle).toFloat()
            val s = sin(angle).toFloat()
            canvas.drawLine(cx + outer * c, cy + outer * s, cx + inner * c, cy + inner * s, stroke)
            if (major) {
                val at = outer - context.dp(LABEL_INSET)
                canvas.drawText(kmh.toString(), cx + at * c, cy + at * s + label.textSize * BASELINE, label)
            }
        }
    }

    private fun angleOf(kmh: Int): Float = START + SWEEP * kmh.coerceIn(0, MAX_KMH) / MAX_KMH

    private companion object {
        const val START = 135f
        const val SWEEP = 270f
        const val MAX_KMH = 240
        const val MINOR = 10
        const val MAJOR = 20
        const val BORDER = 2f
        const val BAND = 12f
        const val BAND_INSET = 8f
        const val TICK_INSET = 18f
        const val MAJOR_LENGTH = 24f
        const val MINOR_LENGTH = 12f
        const val MAJOR_WIDTH = 3f
        const val MINOR_WIDTH = 1.5f
        const val LABEL_INSET = 44f
        const val LABEL_SP = 22f
        const val NEEDLE = 7f
        const val NEEDLE_INSET = 40f
        const val HUB = 0.4f
        const val BASELINE = 0.33f
    }
}
