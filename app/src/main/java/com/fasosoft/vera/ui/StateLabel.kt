package com.fasosoft.vera.ui

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.widget.TextView
import androidx.annotation.AttrRes
import com.fasosoft.vera.R

/** Couleurs d'état : tout va bien, attention, danger. */
private val STATES = setOf(R.attr.veraPositive, R.attr.veraPositiveStrong, R.attr.veraWarning, R.attr.veraDanger)

private const val PILL_RADIUS_DP = 10f
private const val PILL_PAD_H_DP = 12f
private const val PILL_PAD_V_DP = 4f

/** Vrai pour les thèmes de jour P1 « Clair renforcé » (v0.25). */
val TextView.pleinSoleil: Boolean get() = context.themeBoolean(R.attr.veraPleinSoleil)

/**
 * Colore un texte selon un attribut du thème. Pour un état (tout va bien, attention, danger) de
 * jour, P1 « Clair renforcé » (v0.25) : pastille pleine de la couleur de l'état et texte blanc,
 * plus lisibles au soleil qu'un texte coloré. La nuit, ou pour une autre couleur, simple couleur
 * de texte ; une pastille posée avant est retirée.
 */
fun TextView.stateColor(@AttrRes color: Int) {
    if (color !in STATES || !pleinSoleil) {
        clearState()
        setTextColor(context.themeColor(color))
        return
    }
    if (getTag(R.id.vera_state_pill) == null) {
        setTag(R.id.vera_state_pill, Saved(background, textColors))
        pad(1)
    }
    background = GradientDrawable().apply {
        cornerRadius = context.dp(PILL_RADIUS_DP)
        setColor(context.themeColor(color))
    }
    setTextColor(Color.WHITE)
}

/** Retire la pastille d'état éventuelle et rend au texte son fond et sa couleur d'origine. */
fun TextView.clearState() {
    val saved = getTag(R.id.vera_state_pill) as? Saved ?: return
    setTag(R.id.vera_state_pill, null)
    pad(-1)
    background = saved.background
    setTextColor(saved.colors)
}

private class Saved(val background: Drawable?, val colors: ColorStateList)

private fun TextView.pad(sign: Int) {
    val h = context.dp(PILL_PAD_H_DP).toInt() * sign
    val v = context.dp(PILL_PAD_V_DP).toInt() * sign
    setPaddingRelative(paddingStart + h, paddingTop + v, paddingEnd + h, paddingBottom + v)
}
