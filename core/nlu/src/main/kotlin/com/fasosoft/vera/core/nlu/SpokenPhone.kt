package com.fasosoft.vera.core.nlu

/**
 * Numéro de téléphone dicté (v0.34), par paires comme on le dit au Burkina : « soixante-dix douze
 * trente-quatre cinquante-six » → « 70123456 », « zéro un » → « 01 » ; ou en chiffres.
 */
object SpokenPhone {
    private const val MIN_DIGITS = 4
    private const val FOUR = 4
    private const val TEN = 10
    private const val ELEVEN = 11
    private const val NINETEEN = 19
    private const val TWENTY = 20
    private const val SIXTY = 60
    private const val EIGHTY = 80
    private const val NINETY = 90

    /** Chiffres du numéro dit dans [text], ou null s'il en a moins de quatre. */
    fun number(text: String): String? {
        val groups = mutableListOf<String>()
        var current = mutableListOf<String>()
        val words = TextNormalizer.normalize(text).split(' ').filter(FrenchNumbers::isNumberWord)
        for ((index, word) in words.withIndex()) {
            // « quatre » suivi de « vingt » commence un nouveau groupe : « quatre-vingt quatre-vingt-onze »
            val startsEighty = word == "quatre" && words.getOrNull(index + 1).let { it == "vingt" || it == "vingts" }
            if (current.isNotEmpty() && (startsEighty || !continues(current, word))) {
                groups += group(current)
                current = mutableListOf()
            }
            if (word != "et" || current.isNotEmpty()) current += word
        }
        if (current.isNotEmpty()) groups += group(current)
        return groups.joinToString("").takeIf { it.length >= MIN_DIGITS }
    }

    /** Vrai si [word] prolonge le nombre en cours ; un nombre en chiffres est toujours un groupe à lui. */
    private fun continues(current: List<String>, word: String): Boolean {
        val value = FrenchNumbers.parse(current.joinToString(" "))?.toInt()
        val digits = word.all(Char::isDigit) || current.last().all(Char::isDigit)
        return value != null && !digits && joins(value, current.last(), word)
    }

    /** « soixante » + « dix », « vingt » + « et » + « un », « quatre » + « vingt », « trente » + « quatre ». */
    private fun joins(value: Int, last: String, word: String): Boolean {
        val next = FrenchNumbers.parse(word)?.toInt()
        return when {
            word == "et" -> value % TEN == 0 && value in TWENTY..SIXTY
            last == "et" -> next == 1 || next == ELEVEN
            word == "vingt" || word == "vingts" -> value == FOUR
            next == null -> false
            next < TEN -> value % TEN == 0 && value in TEN..NINETY
            else -> next in TEN..NINETEEN && (value == SIXTY || value == EIGHTY)
        }
    }

    private fun group(words: List<String>): String = if (words.all { w -> w.all(Char::isDigit) }) {
        words.joinToString("")
    } else {
        FrenchNumbers.parse(words.joinToString(" ")).toString()
    }
}
