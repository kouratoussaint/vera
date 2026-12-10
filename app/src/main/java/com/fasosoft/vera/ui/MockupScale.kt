package com.fasosoft.vera.ui

import android.content.Context
import android.content.res.Configuration
import android.util.DisplayMetrics
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Échelle des maquettes : 1 px de maquette = 1 dp sur un écran de 1280 × 800 px. Sur un écran
 * d'une autre densité ou d'une autre taille, la densité est recalculée pour que la maquette tienne
 * entière à l'écran (la plus petite des deux échelles, largeur ou hauteur). La taille du texte
 * suit le réglage de Vera ([TextSize], v0.21), pas celui d'Android, qui déformerait les écrans.
 */
object MockupScale {
    const val WIDTH_DP = 1280
    const val HEIGHT_DP = 800

    /** Configuration à appliquer à un écran, ou `null` si l'écran est déjà à l'échelle. */
    fun override(base: Context, fontScale: Float = 1f): Configuration? {
        val metrics = base.resources.displayMetrics
        val dpi = densityDpi(metrics.widthPixels, metrics.heightPixels)
        val current = base.resources.configuration
        if (dpi == current.densityDpi && current.fontScale == fontScale) return null
        val long = max(metrics.widthPixels, metrics.heightPixels)
        val short = min(metrics.widthPixels, metrics.heightPixels)
        val density = dpi / DisplayMetrics.DENSITY_DEFAULT.toFloat()
        return Configuration().apply {
            densityDpi = dpi
            this.fontScale = fontScale
            val landscape = metrics.widthPixels >= metrics.heightPixels
            screenWidthDp = ((if (landscape) long else short) / density).toInt()
            screenHeightDp = ((if (landscape) short else long) / density).toInt()
            smallestScreenWidthDp = (short / density).toInt()
        }
    }

    /** Densité (en dpi) pour que 1280 × 800 dp tiennent dans l'écran, en paysage. */
    fun densityDpi(widthPx: Int, heightPx: Int): Int {
        val long = max(widthPx, heightPx).toFloat()
        val short = min(widthPx, heightPx).toFloat()
        val scale = min(long / WIDTH_DP, short / HEIGHT_DP)
        return (scale * DisplayMetrics.DENSITY_DEFAULT).roundToInt().coerceAtLeast(MIN_DPI)
    }

    private const val MIN_DPI = 80
}
