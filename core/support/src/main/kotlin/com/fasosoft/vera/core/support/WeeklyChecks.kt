package com.fasosoft.vera.core.support

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Contrôles avant départ (v0.56, « Au quotidien ») : pneus, niveaux et feux, une fois par semaine.
 * Vera le rappelle à la première salutation du jour où ils sont dus, une fois par jour au plus ;
 * seule la date du dernier contrôle est gardée.
 */
object WeeklyChecks {
    const val EVERY_DAYS = 7L

    /** Dus si jamais faits, ou faits il y a [EVERY_DAYS] jours ou plus. */
    fun due(lastDone: LocalDate?, today: LocalDate): Boolean =
        lastDone == null || ChronoUnit.DAYS.between(lastDone, today) >= EVERY_DAYS

    /** Rappel à dire aujourd'hui : dus, et pas encore rappelés ce jour-là. */
    fun remindToday(lastDone: LocalDate?, lastReminded: LocalDate?, today: LocalDate): Boolean =
        due(lastDone, today) && lastReminded != today

    /** Jours avant le prochain contrôle (0 s'il est dû). */
    fun daysLeft(lastDone: LocalDate?, today: LocalDate): Long =
        lastDone?.let { (EVERY_DAYS - ChronoUnit.DAYS.between(it, today)).coerceAtLeast(0) } ?: 0
}
