package com.fasosoft.vera.core.nlu

/**
 * Erreurs d'écoute connues du petit modèle hors ligne, relevées dans les rapports d'essai
 * (v0.64, rapport du 11 déc. 2026 ; v0.76, rapport du 13 déc. ; v1.1.0, rapport du 28 déc.), corrigées avant la
 * compréhension. Chaque règle est étroite :
 * elle ne touche qu'une suite de mots qui n'a pas d'autre sens pour Vera.
 */
object Mishearings {
    private val rules: List<Pair<Regex, String>> = listOf(
        // « emmène-moi à Ouaga » entendu « ahmed mois à ouaga » (prénom du répertoire)
        Regex("\\bahmed (moi|mois|moins)\\b") to "emmène-moi",
        // v1.1.0 (rapport du 28 déc.) : « emmène-moi à Ouaga » entendu « à le mois ouaga »
        Regex("^(?:à|a) le (?:moi|mois|moins)(?: à)?(?= |$)") to "emmène-moi à",
        // « combien font quinze fois trois » entendu « combien font quinze voix droits »
        Regex("\\b(font|fait|calcule)( [a-z0-9éèêàùç-]+)? voix\\b") to "$1$2 fois",
        Regex("\\b(fois|plus|moins|divisé par) droits?\\b") to "$1 trois",
        // v0.76 : « thème Synapse » entendu « thème support »
        Regex("\\b(th[eè]me|accueil) support\\b") to "$1 synapse",
    )

    /** La phrase entendue, corrigée ; telle quelle si aucune règle ne s'applique. */
    fun fix(heard: String): String {
        val lower = heard.lowercase()
        val fixed = rules.fold(lower) { text, (rule, replacement) -> rule.replace(text, replacement) }
        return if (fixed == lower) heard else fixed
    }
}
