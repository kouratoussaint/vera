package com.fasosoft.vera.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import com.fasosoft.vera.R
import com.fasosoft.vera.ui.themeBoolean

/**
 * Paysage du thème Horizon (v0.51, ADR 0032) : ciel au coucher de soleil, soleil et trois
 * lignes de collines, d'après la maquette. Plus sombre la nuit pour garder le texte blanc lisible.
 */
class HorizonHeroView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val day = context.themeBoolean(R.attr.veraPleinSoleil)
    private val sky = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sun = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val colors = if (day) DAY else NIGHT

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        sky.shader = LinearGradient(
            0f,
            0f,
            0f,
            h.toFloat(),
            intArrayOf(colors[0], colors[1], colors[2]),
            floatArrayOf(0f, MID_STOP, 1f),
            Shader.TileMode.CLAMP,
        )
        sun.shader = RadialGradient(
            w * SUN_X,
            h * SUN_Y,
            h * SUN_R,
            intArrayOf(SUN_CORE, SUN_GLOW, SUN_GLOW and TRANSPARENT_MASK),
            floatArrayOf(0f, SUN_EDGE, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawRect(0f, 0f, w, h, sky)
        canvas.drawCircle(w * SUN_X, h * SUN_Y, h * SUN_R, sun)
        HILLS.forEachIndexed { index, line ->
            hill.color = colors[HILL_COLORS + index]
            path.reset()
            path.moveTo(0f, h * line.start)
            path.cubicTo(w * THIRD, h * line.first, w * TWO_THIRDS, h * line.second, w, h * line.end)
            path.lineTo(w, h)
            path.lineTo(0f, h)
            path.close()
            canvas.drawPath(path, hill)
        }
    }

    /** Ligne de collines : hauteur à gauche, deux points de contrôle, hauteur à droite (part de la hauteur). */
    private data class Hill(val start: Float, val first: Float, val second: Float, val end: Float)

    private companion object {
        const val MID_STOP = 0.55f
        const val SUN_X = 0.66f
        const val SUN_Y = 0.69f
        const val SUN_R = 0.33f
        const val SUN_EDGE = 0.6f
        const val SUN_CORE = 0xFFFFF4C2.toInt()
        const val SUN_GLOW = 0xFFFFD36B.toInt()
        const val TRANSPARENT_MASK = 0x00FFFFFF
        const val THIRD = 0.33f
        const val TWO_THIRDS = 0.66f
        const val HILL_COLORS = 3
        val HILLS = listOf(
            Hill(0.71f, 0.62f, 0.70f, 0.66f),
            Hill(0.81f, 0.74f, 0.82f, 0.80f),
            Hill(0.90f, 0.86f, 0.91f, 0.89f),
        )
        val NIGHT = intArrayOf(
            0xFF2A1B6E.toInt(),
            0xFF6D3FA8.toInt(),
            0xFFD9705A.toInt(),
            0xFF5A3A9E.toInt(),
            0xFF3A2580.toInt(),
            0xFF21164F.toInt(),
        )
        val DAY = intArrayOf(
            0xFF5B3FD0.toInt(),
            0xFF9A55C8.toInt(),
            0xFFD9765A.toInt(),
            0xFF8E5BC9.toInt(),
            0xFF5A3AA8.toInt(),
            0xFF3A2580.toInt(),
        )
    }
}
