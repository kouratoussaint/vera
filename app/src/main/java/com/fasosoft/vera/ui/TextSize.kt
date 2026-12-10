package com.fasosoft.vera.ui

/**
 * Taille du texte de Vera (v0.21), réglée dans Apparence. « Grand » (par défaut) ajoute environ
 * 2 sp aux textes courants des maquettes ; « Très grand » pour une lecture à bout de bras.
 */
@Suppress("MagicNumber") // Échelles du texte, lues telles quelles
enum class TextSize(val scale: Float) {
    NORMAL(1f),
    LARGE(1.12f),
    EXTRA_LARGE(1.25f),
    ;

    companion object {
        val DEFAULT = LARGE

        fun of(name: String?): TextSize = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}
