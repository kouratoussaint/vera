package com.fasosoft.vera.ui

import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import androidx.annotation.StyleRes
import com.fasosoft.vera.R

/**
 * Les trois apparences de Vera (ADR 0008), chacune en variante de nuit ([style]) et de jour
 * ([dayStyle], F28). [AURORE] est le thème par défaut.
 *
 * Les couleurs d'aperçu servent seulement à l'écran « Apparence », qui montre chaque thème
 * avant de le choisir ; les écrans, eux, lisent les attributs du thème actif.
 */
enum class VeraTheme(
    @StyleRes val style: Int,
    @StyleRes val dayStyle: Int,
    @StringRes val label: Int,
    @StringRes val description: Int,
    val preview: Preview,
) {
    AURORE(
        R.style.Theme_Vera_Aurore,
        R.style.Theme_Vera_Aurore_Jour,
        R.string.theme_aurore,
        R.string.theme_aurore_description,
        Preview(
            R.color.aurore_background,
            R.color.aurore_surface,
            R.color.aurore_accent,
            R.color.aurore_text,
            "sans-serif-thin",
        ),
    ),
    CARBONE(
        R.style.Theme_Vera_Carbone,
        R.style.Theme_Vera_Carbone_Jour,
        R.string.theme_carbone,
        R.string.theme_carbone_description,
        Preview(
            R.color.carbone_background,
            R.color.carbone_surface,
            R.color.carbone_accent,
            R.color.carbone_text,
            "sans-serif-condensed",
        ),
    ),
    HARMATTAN(
        R.style.Theme_Vera_Harmattan,
        R.style.Theme_Vera_Harmattan_Jour,
        R.string.theme_harmattan,
        R.string.theme_harmattan_description,
        Preview(
            R.color.harmattan_background,
            R.color.harmattan_surface,
            R.color.harmattan_accent,
            R.color.harmattan_text,
            "sans-serif-light",
        ),
    ),

    /** v0.50 : turquoise, cadran au centre et voiture vue de dessus (ADR 0031). */
    LAGON(
        R.style.Theme_Vera_Lagon,
        R.style.Theme_Vera_Lagon_Jour,
        R.string.theme_lagon,
        R.string.theme_lagon_description,
        Preview(
            R.color.lagon_background,
            R.color.lagon_surface,
            R.color.lagon_accent,
            R.color.lagon_text,
            "sans-serif-thin",
        ),
    ),
    ;

    /** Couleurs et police montrées dans la vignette d'aperçu. */
    data class Preview(
        @ColorRes val background: Int,
        @ColorRes val surface: Int,
        @ColorRes val accent: Int,
        @ColorRes val text: Int,
        val numbersFont: String,
    )

    companion object {
        val DEFAULT = AURORE

        /** Thème enregistré, ou [DEFAULT] si la valeur est absente ou inconnue. */
        fun fromName(name: String?): VeraTheme = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}
