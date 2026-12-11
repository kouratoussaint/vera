package com.fasosoft.vera.feature.followup

import java.time.LocalDate
import java.time.YearMonth

/** v0.44 : période du carnet à envoyer : ce mois-ci, le mois dernier, ou tout le carnet. */
enum class TripPeriod {
    THIS_MONTH,
    LAST_MONTH,
    ALL,
    ;

    /** Mois couvert, `null` pour tout le carnet. */
    fun month(today: LocalDate): YearMonth? = when (this) {
        THIS_MONTH -> YearMonth.from(today)
        LAST_MONTH -> YearMonth.from(today).minusMonths(1)
        ALL -> null
    }

    /** Trajets de la période. */
    fun keep(trips: List<TripEntry>, today: LocalDate): List<TripEntry> {
        val month = month(today) ?: return trips
        return trips.filter { YearMonth.from(it.date) == month }
    }
}
