package com.fasosoft.vera.ui.views

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable

/** Un halo elliptique : centre en fraction de l'écran, rayons en pixels, couleur au centre. */
data class Glow(val centerX: Float, val centerY: Float, val radiusX: Float, val radiusY: Float, val color: Int)

/**
 * Fond d'Aurore : couleur unie et halos elliptiques en dégradé radial (`radial-gradient(ellipse …)`
 * de la maquette), qui s'éteignent à 70 % du rayon. Dessiné une fois : ni flou ni animation.
 */
class GlowDrawable(private val background: Int, private val glows: List<Glow>) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val matrix = Matrix()

    override fun draw(canvas: Canvas) {
        canvas.drawColor(background)
        val b = bounds
        glows.filter { Color.alpha(it.color) > 0 }.forEach { glow ->
            val cx = b.left + b.width() * glow.centerX
            val cy = b.top + b.height() * glow.centerY
            val gradient = RadialGradient(
                0f,
                0f,
                glow.radiusX,
                intArrayOf(glow.color, Color.TRANSPARENT),
                floatArrayOf(0f, FADE),
                Shader.TileMode.CLAMP,
            )
            matrix.reset()
            matrix.setScale(1f, glow.radiusY / glow.radiusX)
            matrix.postTranslate(cx, cy)
            gradient.setLocalMatrix(matrix)
            paint.shader = gradient
            canvas.drawRect(b, paint)
        }
    }

    override fun onBoundsChange(bounds: Rect) = invalidateSelf()

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE

    private companion object {
        const val FADE = 0.7f
    }
}
