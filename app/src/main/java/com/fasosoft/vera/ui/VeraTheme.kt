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

    /** v0.51 : route en perspective animée (ADR 0032). */
    NEON(
        R.style.Theme_Vera_Neon,
        R.style.Theme_Vera_Neon_Jour,
        R.string.theme_neon,
        R.string.theme_neon_description,
        Preview(
            R.color.neon_background,
            R.color.neon_surface,
            R.color.neon_accent,
            R.color.neon_text,
            "sans-serif",
        ),
    ),

    /** v0.51 : grand cadran noir et or (ADR 0032). */
    CADRAN(
        R.style.Theme_Vera_Cadran,
        R.style.Theme_Vera_Cadran_Jour,
        R.string.theme_cadran,
        R.string.theme_cadran_description,
        Preview(
            R.color.cadran_background,
            R.color.cadran_surface,
            R.color.cadran_accent,
            R.color.cadran_text,
            "sans-serif-condensed",
        ),
    ),

    /** v0.51 : paysage et cartes claires (ADR 0032). */
    HORIZON(
        R.style.Theme_Vera_Horizon,
        R.style.Theme_Vera_Horizon_Jour,
        R.string.theme_horizon,
        R.string.theme_horizon_description,
        Preview(
            R.color.horizon_background,
            R.color.horizon_surface,
            R.color.horizon_accent,
            R.color.horizon_text,
            "sans-serif-light",
        ),
    ),

    /** v0.51 : compteur à aiguille, rouge et carbone (ADR 0032). */
    COURSE(
        R.style.Theme_Vera_Course,
        R.style.Theme_Vera_Course_Jour,
        R.string.theme_course,
        R.string.theme_course_description,
        Preview(
            R.color.course_background,
            R.color.course_surface,
            R.color.course_accent,
            R.color.course_text,
            "sans-serif-condensed",
        ),
    ),

    /** v0.57 : style IA, accueil libre : blocs à placer et à redimensionner (ADR 0035). */
    SYNAPSE(
        R.style.Theme_Vera_Synapse,
        R.style.Theme_Vera_Synapse_Jour,
        R.string.theme_synapse,
        R.string.theme_synapse_description,
        Preview(
            R.color.synapse_background,
            R.color.synapse_surface,
            R.color.synapse_accent,
            R.color.synapse_text,
            "sans-serif-medium",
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
