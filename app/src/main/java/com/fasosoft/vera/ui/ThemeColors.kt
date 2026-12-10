package com.fasosoft.vera.ui

import android.content.Context
import android.util.TypedValue
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt

/** Couleur d'un attribut du thème actif (par exemple `R.attr.veraDanger`), comme le ferait un layout. */
@ColorInt
fun Context.themeColor(@AttrRes attr: Int): Int {
    val value = TypedValue()
    check(theme.resolveAttribute(attr, value, true)) { "Attribut de thème absent : $attr" }
    return if (value.resourceId != 0) getColor(value.resourceId) else value.data
}

/** Dimension d'un attribut du thème actif, en pixels. */
fun Context.themeDimension(@AttrRes attr: Int): Float {
    val value = TypedValue()
    check(theme.resolveAttribute(attr, value, true)) { "Attribut de thème absent : $attr" }
    return value.getDimension(resources.displayMetrics)
}

/** Ressource (police, mise en page) désignée par un attribut du thème actif. */
fun Context.themeResource(@AttrRes attr: Int): Int {
    val value = TypedValue()
    check(theme.resolveAttribute(attr, value, true)) { "Attribut de thème absent : $attr" }
    return value.resourceId
}

/** Valeur entière d'un attribut (énumération) du thème actif. */
fun Context.themeInt(@AttrRes attr: Int): Int {
    val value = TypedValue()
    check(theme.resolveAttribute(attr, value, true)) { "Attribut de thème absent : $attr" }
    return value.data
}

/** Valeur booléenne d'un attribut du thème actif (faux s'il est absent). */
fun Context.themeBoolean(@AttrRes attr: Int): Boolean {
    val value = TypedValue()
    return theme.resolveAttribute(attr, value, true) && value.data != 0
}
