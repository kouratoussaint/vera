package com.fasosoft.vera.launcher

import android.content.res.ColorStateList
import android.graphics.Outline
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.TextView
import androidx.annotation.ColorInt
import com.fasosoft.vera.ui.dp

/** Icône à gauche du texte, à la taille de la maquette et teintée. */
fun TextView.startIcon(sizeDp: Float, @ColorInt color: Int?) {
    val icon = compoundDrawablesRelative[0]?.mutate() ?: return
    val size = context.dp(sizeDp).toInt()
    icon.setBounds(0, 0, size, size)
    setCompoundDrawablesRelative(icon, null, null, null)
    compoundDrawableTintList = ColorStateList.valueOf(color ?: currentTextColor)
}

/** Icône et texte centrés ensemble dans le bouton (barre du lanceur). */
fun TextView.centerWithIcon() {
    compoundDrawableTintList = textColors
    // v0.51 : icône au-dessus du nom (Néon) : la gravité centre déjà, rien à décaler
    if (compoundDrawablesRelative[0] == null) return
    addOnLayoutChangeListener { view, left, _, right, _, oldLeft, _, oldRight, _ ->
        if (right - left == oldRight - oldLeft && paddingStart != 0) return@addOnLayoutChangeListener
        val text = view as TextView
        val icon = text.compoundDrawablesRelative[0]?.bounds?.width() ?: 0
        val content = icon + text.compoundDrawablePadding + text.paint.measureText(text.text.toString()).toInt()
        val side = ((right - left - content) / 2).coerceAtLeast(0)
        text.post { text.setPaddingRelative(side, 0, 0, 0) }
    }
}

/** Arrondit le contenu (pochette) à la forme de la maquette. */
fun View.roundOutline(radiusDp: Float) {
    val radius = context.dp(radiusDp)
    outlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setRoundRect(0, 0, view.width, view.height, radius)
        }
    }
    clipToOutline = true
}

/** Lit un réglage posé en `android:tag` dans la mise en page (« gap:12;divider »). */
fun View.tagValue(key: String): String? =
    (tag as? String)?.split(';')?.map { it.split(':') }?.firstOrNull { it[0] == key }?.let { it.getOrNull(1) ?: "" }
