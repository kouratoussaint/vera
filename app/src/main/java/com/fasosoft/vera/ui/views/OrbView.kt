package com.fasosoft.vera.ui.views

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.res.use
import androidx.core.graphics.ColorUtils
import com.fasosoft.vera.R
import com.fasosoft.vera.ui.themeColor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Orbe vocal d'Aurore : halo en dégradé radial (cyan puis violet), disque de verre et barres de
 * l'onde. Mesures de la maquette pour 300 dp. Statique ; les barres ne bougent que pendant
 * l'écoute ([listening]).
 */
class OrbView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    /** Orbe de l'accueil (300 dp, 7 barres) ou orbe compact du lanceur (120 dp, 5 barres). */
    private val shape: OrbShape = context.obtainStyledAttributes(attrs, R.styleable.OrbView).use {
        if (it.getBoolean(R.styleable.OrbView_orbCompact, false)) OrbShape.COMPACT else OrbShape.HOME
    }
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glass = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color =
            ColorUtils.setAlphaComponent(Color.WHITE, GLASS_ALPHA)
    }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ColorUtils.setAlphaComponent(Color.WHITE, RING_ALPHA)
    }
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var phase = 0f
    private var animator: ValueAnimator? = null

    /** Vrai pendant l'écoute : seule animation permise (2 Go de RAM). */
    var listening: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            if (value) start() else stop()
        }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val size = min(w, h).toFloat()
        val cx = w / 2f
        val cy = h / 2f - size * (HALF - CENTER_Y)
        val radius = hypot(size / 2f, size * (1 - CENTER_Y))
        val accent = context.themeColor(R.attr.veraAccent)
        val violet = context.themeColor(R.attr.veraAccent2)
        halo.shader = RadialGradient(
            cx,
            cy,
            radius,
            intArrayOf(
                ColorUtils.setAlphaComponent(accent, shape.halo.startAlpha),
                ColorUtils.setAlphaComponent(violet, shape.halo.midAlpha),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0f, shape.halo.mid, shape.halo.end),
            Shader.TileMode.CLAMP,
        )
        ring.strokeWidth = size / shape.design
    }

    override fun onDraw(canvas: Canvas) {
        val size = min(width, height).toFloat()
        val unit = size / shape.design
        val cx = width / 2f
        val cy = height / 2f
        canvas.drawCircle(cx, cy, size / 2f, halo)
        canvas.drawCircle(cx, cy, shape.inner * unit, glass)
        canvas.drawCircle(cx, cy, shape.inner * unit - ring.strokeWidth / 2, ring)
        val bars = shape.bars
        val total = bars.size * shape.bar + (bars.size - 1) * shape.bar
        var x = cx - total * unit / 2f
        bars.forEachIndexed { index, (height, color) ->
            val wave = if (listening) (1f + WAVE * sin(phase + index * WAVE_STEP)) else 1f
            val h = height * unit * wave
            bar.color = color
            rect.set(x, cy - h / 2f, x + shape.bar * unit, cy + h / 2f)
            canvas.drawRoundRect(rect, shape.bar / 2 * unit, shape.bar / 2 * unit, bar)
            x += (shape.bar + shape.bar) * unit
        }
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    private fun start() {
        animator = ValueAnimator.ofFloat(0f, TWO_PI).apply {
            duration = WAVE_MS
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                phase = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun stop() {
        animator?.cancel()
        animator = null
        phase = 0f
        invalidate()
    }

    private companion object {
        const val HALF = 0.5f
        const val CENTER_Y = 0.45f
        const val GLASS_ALPHA = 18
        const val RING_ALPHA = 71
        const val WAVE = 0.35f
        const val WAVE_STEP = 0.9f
        const val WAVE_MS = 900L
        const val TWO_PI = (2 * Math.PI).toFloat()
    }
}

/** Halo de l'orbe : arrêt du violet et de la fin, opacités du cyan et du violet (0 à 255). */
private data class Halo(val mid: Float, val end: Float, val startAlpha: Int, val midAlpha: Int)

/**
 * Mesures des deux orbes des maquettes (accueil Main, lanceur LanceurAurore), en dp de maquette :
 * taille, rayon du disque, largeur (et écart) des barres, halo, hauteur et couleur de chaque barre.
 */
@Suppress("MagicNumber") // Valeurs relevées dans les maquettes du Labo
private enum class OrbShape(
    val design: Float,
    val inner: Float,
    val bar: Float,
    val halo: Halo,
    val bars: List<Pair<Float, Int>>,
) {
    HOME(
        design = 300f,
        inner = 85f,
        bar = 7f,
        halo = Halo(mid = 0.42f, end = 0.7f, startAlpha = 115, midAlpha = 71),
        bars = listOf(
            16f to 0xFF67E8F9.toInt(),
            34f to 0xFF5EEAD4.toInt(),
            58f to 0xFF22D3EE.toInt(),
            82f to 0xFF818CF8.toInt(),
            60f to 0xFFA78BFA.toInt(),
            38f to 0xFFC4B5FD.toInt(),
            18f to 0xFFDDD6FE.toInt(),
        ),
    ),
    COMPACT(
        design = 120f,
        inner = 36f,
        bar = 4f,
        halo = Halo(mid = 0.5f, end = 0.72f, startAlpha = 128, midAlpha = 77),
        bars = listOf(
            12f to 0xFF67E8F9.toInt(),
            26f to 0xFF22D3EE.toInt(),
            38f to 0xFF818CF8.toInt(),
            24f to 0xFFA78BFA.toInt(),
            12f to 0xFFC4B5FD.toInt(),
        ),
    ),
}
