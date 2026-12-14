package com.fasosoft.vera.core.sync

/**
 * v0.78 (demande 2 de « Dev Vera Mobile ») : marque, modèle, année, carrosserie et couleur d'un
 * véhicule, facultatifs. Les deux côtés parlent des mêmes valeurs : celles de Vera Mobile 0.12
 * (`CarShape`, `CarColor`). Vera fait foi ; aucune image ni logo de constructeur, aucun internet.
 */
object VehicleLook {
    val BODIES = listOf("BERLINE", "CITADINE", "SUV", "PICKUP", "BREAK", "MONOSPACE", "UTILITAIRE")
    val COLORS = listOf("BLANC", "ARGENT", "GRIS", "NOIR", "BLEU", "ROUGE", "BEIGE", "VERT")
    const val MAX_MAKE = 30
    const val MAX_MODEL = 40
    const val MIN_YEAR = 1950

    /** Texte nettoyé (espaces resserrés) ; vide → null ; trop long → null aussi ([valid] le refuse). */
    fun text(value: String?, max: Int): String? =
        value?.trim()?.replace(Regex("\\s+"), " ")?.takeIf { it.isNotEmpty() && it.length <= max }

    /** Année de 1950 à l'année prochaine. */
    fun year(value: Int?, currentYear: Int): Int? = value?.takeIf { it in MIN_YEAR..currentYear + 1 }

    fun body(value: String?): String? = value?.takeIf { it in BODIES }

    fun color(value: String?): String? = value?.takeIf { it in COLORS }
}
