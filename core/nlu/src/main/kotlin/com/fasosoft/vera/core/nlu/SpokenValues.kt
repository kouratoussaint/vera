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
        "pour", "de", "à", "kilomètres",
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

    private const val MIN_YEAR = 2000
    private const val MAX_YEAR = 2100
}
