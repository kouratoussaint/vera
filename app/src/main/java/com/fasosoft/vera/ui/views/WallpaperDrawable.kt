package com.fasosoft.vera.ui.views

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.util.TypedValue
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.core.graphics.ColorUtils
import com.fasosoft.vera.R
import com.fasosoft.vera.ui.themeBoolean
import com.fasosoft.vera.ui.themeColor

/**
 * Fond d'écran d'Aurore (essai) : une image en plein écran, recadrée au centre, sous un fondu vers
 * la couleur de fond du thème. Le haut laisse voir le ciel, le bas où sont les cartes se fond
 * presque entièrement dans le fond. De jour (P1), le fondu est plus fort pour garder les contrastes.
 */
class WallpaperDrawable(
    private val image: Bitmap,
    @ColorInt private val background: Int,
    private val fade: FloatArray,
) : Drawable() {
    private val imagePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val fadePaint = Paint()
    private val matrix = Matrix()

    override fun onBoundsChange(bounds: Rect) {
        val scale = maxOf(bounds.width() / image.width.toFloat(), bounds.height() / image.height.toFloat())
        matrix.setScale(scale, scale)
        matrix.postTranslate(
            bounds.left + (bounds.width() - image.width * scale) / 2f,
            bounds.top + (bounds.height() - image.height * scale) / 2f,
        )
        fadePaint.shader = LinearGradient(
            0f,
            bounds.top.toFloat(),
            0f,
            bounds.bottom.toFloat(),
            fade.map { ColorUtils.setAlphaComponent(background, (it * OPAQUE).toInt()) }.toIntArray(),
            STOPS,
            Shader.TileMode.CLAMP,
        )
    }

    override fun draw(canvas: Canvas) {
        canvas.drawColor(background)
        canvas.drawBitmap(image, matrix, imagePaint)
        canvas.drawRect(bounds, fadePaint)
    }

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Drawable.getOpacity", ReplaceWith("PixelFormat.OPAQUE"))
    override fun getOpacity(): Int = PixelFormat.OPAQUE

    companion object {
        private const val OPAQUE = 255
        private val STOPS = floatArrayOf(0f, 0.45f, 0.75f, 1f)

        /** Opacité du fondu en haut, au milieu, aux trois quarts et en bas. */
        private val NIGHT_FADE = floatArrayOf(0.05f, 0.45f, 0.8f, 0.9f)
        private val DAY_FADE = floatArrayOf(0.15f, 0.6f, 0.88f, 0.95f)

        private var cached: Pair<Int, Bitmap>? = null

        /** Fond d'écran du thème actif (`veraWallpaper`), ou null s'il n'en a pas. */
        fun forTheme(context: Context): WallpaperDrawable? {
            val value = TypedValue()
            val found = context.theme.resolveAttribute(R.attr.veraWallpaper, value, true)
            val res = value.resourceId.takeIf { found && it != 0 } ?: return null
            val fade = if (context.themeBoolean(R.attr.veraPleinSoleil)) DAY_FADE else NIGHT_FADE
            return WallpaperDrawable(bitmap(context, res), context.themeColor(R.attr.veraBackground), fade)
        }

        /** Une seule image décodée à la fois : l'accueil et le lanceur la partagent. */
        private fun bitmap(context: Context, @DrawableRes res: Int): Bitmap = cached?.takeIf { it.first == res }?.second
            ?: BitmapFactory.decodeResource(context.resources, res).also { cached = res to it }
    }
}
