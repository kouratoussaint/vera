package io.github.kouratoussaint.vera.core.nlu

import java.text.Normalizer
import java.util.Locale

/**
 * Met une phrase reconnue sous une forme stable avant la recherche d'intention :
 * minuscules, sans accents, sans ponctuation, espaces uniques.
 *
 * Exemple : « Vera, quelle HEURE est-il ? » devient « vera quelle heure est il ».
 */
object TextNormalizer {
    private val diacritics = Regex("\\p{Mn}+")
    private val separators = Regex("[-'’]")
    private val notAlphanumeric = Regex("[^a-z0-9 ]")
    private val spaces = Regex("\\s+")

    fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(Locale.FRENCH), Normalizer.Form.NFD)
        return decomposed
            .replace(diacritics, "")
            .replace(separators, " ")
            .replace(notAlphanumeric, " ")
            .replace(spaces, " ")
            .trim()
    }
}
