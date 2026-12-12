package com.fasosoft.vera.mobile.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import com.fasosoft.vera.mobile.R

/**
 * Fond des maquettes : la couleur du thème et deux halos en ellipse, comme leurs
 * `radial-gradient` : cyan en haut (rayons 360 × 300, à 18 % de la hauteur), violet en bas à
 * droite (300 × 260). Couleurs fixes du thème, jamais d'attribut dans un dégradé (leçon de
 * Vera v0.51.1).
 */
class GlowDrawable(context: Context) : Drawable() {
    private val density = context.resources.displayMetrics.density
    private val base = ContextCompat.getColor(context, R.color.vm_background)
    private val cyan = ContextCompat.getColor(context, R.color.vm_glow_cyan)
    private val violet = ContextCompat.getColor(context, R.color.vm_glow_violet)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(canvas: Canvas) {
        canvas.drawColor(base)
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        glow(canvas, w / 2, h * TOP_Y, Ellipse(CYAN_RX, CYAN_RY, cyan))
        glow(canvas, w * RIGHT_X, h, Ellipse(VIOLET_RX, VIOLET_RY, violet))
    }

    private class Ellipse(val radiusX: Float, val radiusY: Float, val color: Int)

    private fun glow(canvas: Canvas, cx: Float, cy: Float, ellipse: Ellipse) {
        val color = ellipse.color
        val rx = ellipse.radiusX * density
        val ry = ellipse.radiusY * density
        val shader =
            RadialGradient(
                0f,
                0f,
                rx,
                intArrayOf(color, color and TRANSPARENT_MASK),
                floatArrayOf(0f, FADE),
                Shader.TileMode.CLAMP,
            )
        shader.setLocalMatrix(
            Matrix().apply {
                setScale(1f, ry / rx)
                postTranslate(cx, cy)
            },
        )
        paint.shader = shader
        canvas.drawRect(bounds, paint)
    }

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Requis par Drawable")
    override fun getOpacity(): Int = PixelFormat.OPAQUE

    private companion object {
        const val TOP_Y = 0.18f
        const val RIGHT_X = 0.9f
        const val CYAN_RX = 360f
        const val CYAN_RY = 300f
        const val VIOLET_RX = 300f
        const val VIOLET_RY = 260f
        const val FADE = 0.7f
        const val TRANSPARENT_MASK = 0x00FFFFFF
    }
}
