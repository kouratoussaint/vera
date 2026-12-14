package com.fasosoft.vera.feature.followup

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * v0.77 : jours du carnet repliés ou dépliés. À l'ouverture de l'écran, les jours de la semaine
 * en cours sont dépliés, les plus anciens repliés ; un appui sur un jour le bascule, et
 * « Tout replier » / « Tout déplier » vaut pour tous. Gardé le temps de la visite. Sans Android.
 */
class TripFolds(private val today: LocalDate) {
    private val chosen = mutableMapOf<LocalDate, Boolean>()

    fun isOpen(day: LocalDate): Boolean = chosen[day] ?: !day.isBefore(weekStart(today))

    fun toggle(day: LocalDate) {
        chosen[day] = !isOpen(day)
    }

    /** Vrai si tous les jours montrés sont dépliés : le bouton propose alors de tout replier. */
    fun allOpen(days: List<LocalDate>): Boolean = days.all(::isOpen)

    fun setAll(days: List<LocalDate>, open: Boolean) = days.forEach { chosen[it] = open }

    companion object {
        fun weekStart(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }
}
