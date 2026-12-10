package com.fasosoft.vera.core.nlu

import java.time.LocalDate
import java.time.YearMonth

/**
 * Valeurs dictées dans une phrase (v0.28) : une date (« le trente et un mars », « au premier juin
 * deux mille vingt-sept ») ou un nombre suivi de son unité (« quarante litres », « trente mille
 * francs »), tels que la reconnaissance vocale les rend.
 */
object SpokenValues {
    private val months = listOf(
        "janvier", "fevrier", "mars", "avril", "mai", "juin",
        "juillet", "aout", "septembre", "octobre", "novembre", "decembre",
    )

    /** Mots à ajouter à la grammaire de la reconnaissance vocale pour dicter une date ou une quantité. */
    val vocabulary: List<String> = listOf(
        "janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre",
        "novembre", "décembre", "premier", "le", "au", "jusqu'au", "litre", "litres", "franc", "francs",
        "pour", "de", "à", "kilomètres", "virgule", "point",
    )

    /** Nombre dit juste avant l'un des mots [units] (« quarante litres » → 40), ou null. */
    fun numberBefore(text: String, units: Set<String>): Long? {
        val words = words(text)
        val at = words.indexOfFirst { it in units }
        if (at <= 0) return null
        var from = at
        while (from > 0 && FrenchNumbers.isNumberWord(words[from - 1])) from--
        return words.subList(from, at).takeIf { it.isNotEmpty() }?.let { FrenchNumbers.parse(it.joinToString(" ")) }
    }

    /** Premier nombre dit dans la phrase (« mets le volume à vingt » → 20), ou null (v0.33). */
    fun firstNumber(text: String): Long? {
        val words = words(text)
        return runs(words).firstOrNull()?.let { FrenchNumbers.parse(words.slice(it).joinToString(" ")) }
    }

    /**
     * Nombre à virgule dit (« quatre-vingt-seize virgule quatre », « cent un point cinq », « 96.4 »)
     * → 96.4 ; un entier seul donne lui-même ; null sans nombre (v0.33, fréquence de la radio).
     */
    fun decimal(text: String): Double? {
        val words = words(text)
        val runs = runs(words)
        val whole = runs.firstOrNull()?.let(words::slice) ?: return null
        val (integer, fraction) = when {
            words.getOrNull(runs.first().last + 1) in DECIMAL_MARKS -> whole to runs.getOrNull(1)?.let(words::slice)
            // « 96.4 » écrit en chiffres arrive en deux morceaux
            whole.size == 2 && whole.all { w -> w.all(Char::isDigit) } -> whole.take(1) to whole.drop(1)
            else -> whole to null
        }
        val decimals = fraction?.let { FrenchNumbers.parse(it.joinToString(" ")) }
        return FrenchNumbers.parse(integer.joinToString(" "))?.let { i ->
            if (decimals == null) i.toDouble() else "$i.$decimals".toDouble()
        }
    }

    /** Positions des suites de mots de nombres (sans « et » au bord), dans l'ordre de la phrase. */
    private fun runs(words: List<String>): List<IntRange> {
        val found = mutableListOf<IntRange>()
        var start = -1
        for (index in 0..words.size) {
            val inNumber = index < words.size && FrenchNumbers.isNumberWord(words[index])
            if (inNumber && start < 0) start = index
            if (!inNumber && start >= 0) {
                var range = start until index
                while (!range.isEmpty() && words[range.first] == "et") range = range.first + 1..range.last
                while (!range.isEmpty() && words[range.last] == "et") range = range.first until range.last
                if (!range.isEmpty()) found += range
                start = -1
            }
        }
        return found
    }

    /**
     * Date dite (« le trente et un mars », « le premier juin deux mille vingt-sept »). Sans année,
     * la prochaine date à venir à partir de [today] ; null si aucun mois ou jour invalide.
     */
    fun date(text: String, today: LocalDate): LocalDate? {
        val words = words(text)
        val at = words.indexOfFirst { it in months }.takeIf { it >= 0 } ?: return null
        val month = months.indexOf(words[at]) + 1
        var from = at
        while (from > 0 && FrenchNumbers.isNumberWord(words[from - 1])) from--
        val day = (if (words.getOrNull(at - 1) == "premier") 1 else words.subList(from, at).numberOrNull())
            ?.takeIf { it >= 1 }
        val year = words.drop(at + 1).takeWhile(FrenchNumbers::isNumberWord).numberOrNull()?.takeIf {
            it in
                MIN_YEAR..MAX_YEAR
        }
        return day?.let { d -> if (year != null) valid(year, month, d) else upcoming(today, month, d) }
    }

    /** Sans année dite : cette année, ou l'an prochain si la date est passée. */
    private fun upcoming(today: LocalDate, month: Int, day: Int): LocalDate? =
        valid(today.year, month, day)?.let { if (it.isBefore(today)) valid(today.year + 1, month, day) else it }

    private fun valid(year: Int, month: Int, day: Int): LocalDate? =
        YearMonth.of(year, month).takeIf { day <= it.lengthOfMonth() }?.atDay(day)

    private fun List<String>.numberOrNull(): Int? =
        takeIf { it.isNotEmpty() }?.let { FrenchNumbers.parse(it.joinToString(" "))?.toInt() }

    private fun words(text: String) = TextNormalizer.normalize(text).split(' ').filter { it.isNotEmpty() }

    private val DECIMAL_MARKS = setOf("virgule", "point")
    private const val MIN_YEAR = 2000
    private const val MAX_YEAR = 2100
}
