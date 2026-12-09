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
