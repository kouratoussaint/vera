package com.fasosoft.vera.core.nlu

/**
 * Compréhension souple (v0.23) : une formulation connue est reconnue par ses mots-clés, dans
 * n'importe quel ordre, et un mot raté est toléré dans les formulations d'au moins trois mots-clés.
 *
 * Les mots-clés d'une formulation sont ses mots sans les mots outils (articles, pronoms, « est »,
 * « s'il te plaît »…), réduits à une forme simple (sans « s » ni « e » final) pour que « changée »,
 * « changés » et « changé » se valent.
 *
 * Classement des candidates :
 * 1. une formulation dont tous les mots-clés sont entendus passe avant une formulation à un mot près ;
 * 2. puis celle qui couvre le plus de mots-clés (« demain c'est quel jour » → la date de demain) ;
 * 3. puis la formulation entendue mot pour mot ;
 * 4. puis la plus longue.
 *
 * Garde-fous : une formulation d'un seul mot-clé n'est reconnue que mot pour mot ; une phrase négative
 * (« ne mets pas la musique ») n'est jamais reconnue de façon souple ; deux intentions différentes à
 * égalité dans la tolérance donnent « pas compris » plutôt qu'un pari ; v0.42 : ces deux demandes
 * sont rendues ([Outcome.rivals]) pour que Vera demande laquelle était voulue.
 */
internal class KeywordMatcher(entries: List<Entry>) {
    /** [phrase] : la formulation telle qu'écrite, pour la redire au conducteur. */
    data class Entry(val words: String, val intent: Intent, val argument: String?, val phrase: String = words)

    /** Meilleure formulation, ou les deux rivales à égalité. */
    data class Outcome(val best: Hit?, val rivals: List<Entry> = emptyList())

    data class Hit(val entry: Entry, val covered: Int, val missing: Int, val exact: Boolean)

    private class Indexed(val entry: Entry, val keywords: Set<String>)

    private val indexed = entries.map { Indexed(it, keywords(it.words)) }

    /** Meilleure formulation pour un texte déjà normalisé, ou null. */
    fun best(text: String): Hit? = outcome(text).best

    /** Meilleure formulation, ou, si deux demandes différentes sont à égalité, ces deux rivales. */
    fun outcome(text: String): Outcome {
        val padded = " $text "
        val heard = keywords(text)
        val negative = text.split(' ').any { it in NEGATIONS }
        val ranked = indexed.mapNotNull { hit(it, padded, heard, negative) }.sortedWith(ORDER)
        val first = ranked.firstOrNull() ?: return Outcome(null)
        val rival = ranked.getOrNull(1)?.takeIf {
            ORDER.compare(first, it) == 0 &&
                (it.entry.intent != first.entry.intent || it.entry.argument != first.entry.argument)
        }
        return if (first.missing > 0 &&
            rival != null
        ) {
            Outcome(null, listOf(first.entry, rival.entry))
        } else {
            Outcome(first)
        }
    }

    private fun hit(indexed: Indexed, padded: String, heard: Set<String>, negative: Boolean): Hit? {
        val keys = indexed.keywords
        val exact = padded.contains(" ${indexed.entry.words} ")
        val covered = keys.count { it in heard }
        val missing = keys.size - covered
        val flexible = !negative &&
            keys.size >= MIN_FLEXIBLE &&
            (missing == 0 || (missing == 1 && keys.size >= MIN_TOLERANT))
        return when {
            exact -> Hit(indexed.entry, keys.size, 0, exact = true)
            flexible -> Hit(indexed.entry, covered, missing, exact = false)
            else -> null
        }
    }

    companion object {
        /** Au moins deux mots-clés pour l'ordre libre, trois pour tolérer un mot raté. */
        private const val MIN_FLEXIBLE = 2
        private const val MIN_TOLERANT = 3
        private const val MIN_STEM = 4

        private val ORDER = compareBy<Hit> { it.missing }
            .thenByDescending { it.covered }
            .thenByDescending { it.exact }
            .thenByDescending { it.entry.words.length }

        private val NEGATIONS = setOf("pas", "jamais", "plus")

        /** Mots outils, écrits comme après [TextNormalizer] (sans accents ni apostrophes). */
        private val FILLERS = setOf(
            "a", "ai", "as", "au", "aux", "c", "ca", "ce", "cet", "cette", "d", "de", "des", "dis", "du", "en",
            "es", "est", "et", "euh", "il", "j", "je", "l", "la", "le", "les", "m", "ma", "me", "mes", "moi",
            "mon", "n", "ne", "nous", "on", "plait", "qu", "que", "s", "suis", "t", "ta", "te", "tes", "toi",
            "ton", "tu", "un", "une", "vera", "y", "bah", "ben", "alors", "donc", "stp", "svp",
        )

        /** Mots-clés d'un texte normalisé. */
        fun keywords(text: String): Set<String> = text.split(' ')
            .filter { it.isNotEmpty() && it !in FILLERS }
            .map(::stem)
            .toSet()

        /** Forme simple : sans « s » final puis sans « e » final, pour les mots assez longs. */
        fun stem(word: String): String {
            val singular = if (word.length >= MIN_STEM && word.endsWith('s')) word.dropLast(1) else word
            return if (singular.length >= MIN_STEM) singular.trimEnd('e') else singular
        }
    }
}
