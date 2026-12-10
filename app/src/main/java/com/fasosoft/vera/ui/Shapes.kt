package com.fasosoft.vera.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt
import androidx.core.content.res.ResourcesCompat
import com.fasosoft.vera.R

/**
 * Fond arrondi des maquettes : couleur, bordure éventuelle et retour tactile. Sans épaisseur donnée,
 * la bordure prend celle du thème (`veraStroke` : 1 dp la nuit, 2 dp le jour, v0.25).
 */
fun Context.panel(
    @ColorInt fill: Int,
    radius: Float,
    @ColorInt stroke: Int? = null,
    strokeDp: Float? = null,
    touchable: Boolean = false,
): android.graphics.drawable.Drawable {
    val shape = GradientDrawable().apply {
        cornerRadius = radius
        setColor(fill)
        stroke?.let {
            val width = strokeDp?.let(::dp) ?: themeDimension(R.attr.veraStroke)
            setStroke(width.toInt().coerceAtLeast(1), it)
        }
    }
    if (!touchable) return shape
    val mask = GradientDrawable().apply {
        cornerRadius = radius
        setColor(android.graphics.Color.WHITE)
    }
    return RippleDrawable(ColorStateList.valueOf(themeColor(R.attr.veraRipple)), shape, mask)
}

/** Panneau standard du thème : verre (Aurore), plaque mate (Carbone) ou terre (Harmattan). */
fun Context.themePanel(@AttrRes radius: Int = R.attr.veraRadiusPanel, touchable: Boolean = false) = panel(
    themeColor(R.attr.veraPanel),
    themeDimension(radius),
    themeColor(R.attr.veraPanelStroke),
    touchable = touchable,
)

fun Context.dp(value: Float): Float =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)

/** Police désignée par un attribut du thème (`R.attr.veraFontDisplay`…). */
fun Context.themeFont(@AttrRes attr: Int): Typeface =
    ResourcesCompat.getFont(this, themeResource(attr)) ?: Typeface.DEFAULT

/** Texte aux mesures de la maquette : taille en sp, police et couleur du thème. */
fun TextView.style(sizeSp: Float, @AttrRes font: Int, @AttrRes color: Int = R.attr.veraText) {
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
    typeface = context.themeFont(font)
    setTextColor(context.themeColor(color))
    includeFontPadding = false
}

/**
 * Agrandit la zone tactile d'une vue dessinée plus petite (bouton retour de 56 dp des maquettes)
 * jusqu'à [minDp] : zones tactiles d'au moins 64 dp (accessibilité).
 */
fun android.view.View.expandTouch(minDp: Float = 64f) {
    val parent = parent as? android.view.View ?: return
    parent.post {
        val rect = android.graphics.Rect()
        getHitRect(rect)
        val min = context.dp(minDp).toInt()
        val dx = ((min - rect.width()) / 2).coerceAtLeast(0)
        val dy = ((min - rect.height()) / 2).coerceAtLeast(0)
        rect.inset(-dx, -dy)
        parent.touchDelegate = android.view.TouchDelegate(rect, this)
    }
}
