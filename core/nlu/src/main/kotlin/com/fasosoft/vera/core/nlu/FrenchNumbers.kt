package com.fasosoft.vera.core.nlu

/**
 * Lit un nombre entier dit en français, tel que la reconnaissance vocale le rend : « cent
 * quarante huit mille trois cent vingt » → 148 320. Accepte aussi des chiffres (« 148 320 »).
 * Les mots qui ne sont pas des nombres sont ignorés.
 */
object FrenchNumbers {
    // Valeur de chaque mot : la table elle-même
    @Suppress("MagicNumber")
    private val units = mapOf(
        "zero" to 0, "un" to 1, "une" to 1, "deux" to 2, "trois" to 3, "quatre" to 4, "cinq" to 5,
        "six" to 6, "sept" to 7, "huit" to 8, "neuf" to 9, "dix" to 10, "onze" to 11, "douze" to 12,
        "treize" to 13, "quatorze" to 14, "quinze" to 15, "seize" to 16, "vingt" to 20, "vingts" to 20,
        "trente" to 30, "quarante" to 40, "cinquante" to 50, "soixante" to 60,
    )

    /** Mots à ajouter à la grammaire de la reconnaissance vocale pour pouvoir dicter un nombre. */
    val vocabulary: List<String> =
        units.keys.map { if (it == "zero") "zéro" else it } + listOf("cent", "cents", "mille", "et")

    fun parse(text: String): Long? {
        val words = TextNormalizer.normalize(text).split(' ').filter { it.isNotEmpty() }
        val digits = words.filter { it.all(Char::isDigit) }
        if (digits.isNotEmpty()) return digits.joinToString("").toLongOrNull()
        var total = 0L
        var current = 0L
        var seen = false
        var previous: String? = null
        for (word in words) {
            when (word) {
                "et" -> Unit
                "cent", "cents" -> current = (if (current == 0L) 1 else current) * HUNDRED
                "mille" -> {
                    total += (if (current == 0L) 1 else current) * THOUSAND
                    current = 0
                }
                // « quatre vingt » : 4 × 20 ; « soixante dix », « quatre vingt dix » : par addition
                "vingt", "vingts" ->
                    current =
                        if (previous == "quatre") current - QUATRE + QUATRE_VINGTS else current + VINGT
                else -> current += units[word]?.toLong() ?: continue
            }
            seen = true
            previous = word
        }
        return if (seen) total + current else null
    }

    /** Vrai pour un mot qui fait partie d'un nombre dit (« trente », « et », « mille », « 148 »). */
    fun isNumberWord(word: String): Boolean =
        word in units || word in JOINERS || word.isNotEmpty() && word.all(Char::isDigit)

    private val JOINERS = setOf("et", "cent", "cents", "mille")

    private const val HUNDRED = 100L
    private const val THOUSAND = 1_000L
    private const val VINGT = 20L
    private const val QUATRE = 4L
    private const val QUATRE_VINGTS = 80L
}
