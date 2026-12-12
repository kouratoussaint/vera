package com.fasosoft.vera.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.core.graphics.ColorUtils
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.launcher.FreeLayout
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.themeColor

/**
 * Fond du thème Synapse (v0.57) : couleur du thème, deux lueurs (violette en haut à droite, cyan en
 * bas à gauche) et une grille de points tous les 16 dp, plus marquée en mode édition (grille de
 * placement des blocs).
 */
class SynapseBackdropView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    View(context, attrs) {
    private val dots = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow1 = Paint()
    private val glow2 = Paint()

    /** Mode édition avec la grille affichée : points plus visibles, à la couleur d'accent. */
    var grid: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        glow1.shader = RadialGradient(
            w * GLOW1_X,
            h * GLOW1_Y,
            context.dp(GLOW_RADIUS),
            context.themeColor(R.attr.veraGlow2),
            0,
            Shader.TileMode.CLAMP,
        )
        glow2.shader = RadialGradient(
            w * GLOW2_X,
            h * GLOW2_Y,
            context.dp(GLOW_RADIUS),
            context.themeColor(R.attr.veraGlow1),
            0,
            Shader.TileMode.CLAMP,
        )
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(context.themeColor(R.attr.veraBackground))
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), glow1)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), glow2)
        val step = context.dp(FreeLayout.GRID.toFloat())
        val color = if (grid) R.attr.veraAccent else R.attr.veraTextSecondary
        dots.color = ColorUtils.setAlphaComponent(context.themeColor(color), if (grid) GRID_ALPHA else DOT_ALPHA)
        val radius = context.dp(if (grid) GRID_DOT else DOT)
        var y = step
        while (y < height) {
            var x = step
            while (x < width) {
                canvas.drawCircle(x, y, radius, dots)
                x += step
            }
            y += step
        }
    }

    private companion object {
        const val GLOW1_X = 0.85f
        const val GLOW1_Y = 0.05f
        const val GLOW2_X = 0.1f
        const val GLOW2_Y = 1f
        const val GLOW_RADIUS = 380f
        const val DOT = 1f
        const val GRID_DOT = 1.3f
        const val DOT_ALPHA = 34
        const val GRID_ALPHA = 90
    }
}
