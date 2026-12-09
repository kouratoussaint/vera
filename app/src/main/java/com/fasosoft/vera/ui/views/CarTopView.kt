package com.fasosoft.vera.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.graphics.ColorUtils
import com.fasosoft.vera.R

/** Un point de contrôle sur la voiture, en coordonnées du tracé (200 × 400). */
data class ControlPoint(val x: Float, val y: Float, val radius: Float, val color: Int, val halo: Float? = null)

/**
 * Voiture vue de dessus : le tracé de la maquette (VectorDrawable aux couleurs du thème) et, par
 * dessus, les points de contrôle colorés selon l'état (moteur, batterie, prise OBD…).
 */
class CarTopView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private var body = context.getDrawable(R.drawable.car_top_outline)
    private var ringWidth = OUTLINE_RING

    var points: List<ControlPoint> = emptyList()
        set(value) {
            field = value
            invalidate()
        }

    /** Tracé « contour » (Mon véhicule) ou « plein » (santé du véhicule), et l'épaisseur du halo. */
    fun setStyle(solid: Boolean) {
        body = context.getDrawable(if (solid) R.drawable.car_top_solid else R.drawable.car_top_outline)
        ringWidth = if (solid) SOLID_RING else OUTLINE_RING
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val scale = minOf(width / VIEW_WIDTH, height / VIEW_HEIGHT)
        val left = (width - VIEW_WIDTH * scale) / 2
        val top = (height - VIEW_HEIGHT * scale) / 2
        body?.setBounds(
            left.toInt(),
            top.toInt(),
            (left + VIEW_WIDTH * scale).toInt(),
            (top + VIEW_HEIGHT * scale).toInt(),
        )
        body?.draw(canvas)
        points.forEach { point ->
            val x = left + point.x * scale
            val y = top + point.y * scale
            dot.color = point.color
            canvas.drawCircle(x, y, point.radius * scale, dot)
            point.halo?.let {
                ring.color = ColorUtils.setAlphaComponent(point.color, HALO_ALPHA)
                ring.strokeWidth = ringWidth * scale
                canvas.drawCircle(x, y, it * scale, ring)
            }
        }
    }

    companion object {
        const val VIEW_WIDTH = 200f
        const val VIEW_HEIGHT = 400f
        private const val OUTLINE_RING = 2f
        private const val SOLID_RING = 3f
        private const val HALO_ALPHA = 102
    }
}
