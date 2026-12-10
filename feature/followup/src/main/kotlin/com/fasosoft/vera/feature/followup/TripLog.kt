package com.fasosoft.vera.feature.followup

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

/**
 * Un trajet du carnet (v0.19) : date, heure de départ, durée, distance et carburant (mesuré par
 * l'OBD ou estimé par les pleins). Aucune position n'est gardée.
 */
data class TripEntry(
    val id: Long = 0,
    val date: LocalDate,
    val start: LocalTime,
    val minutes: Int,
    val km: Double,
    val liters: Double? = null,
    val amount: Int? = null,
)

/** Bilan d'une période : nombre de trajets, distance, temps de route, carburant et coût connus. */
data class TripTotals(val count: Int, val km: Double, val minutes: Int, val liters: Double?, val amount: Int?) {
    /** Vitesse moyenne en km/h, null sans temps de route. */
    val averageKmh: Int? get() = if (minutes > 0) (km * MINUTES_PER_HOUR / minutes).roundToInt() else null

    private companion object {
        const val MINUTES_PER_HOUR = 60
    }
}

/** Calculs du carnet de trajets, sans Android. */
object TripLog {
    /** Trajets gardés : treize mois, pour comparer un mois à celui de l'an passé. */
    const val KEEP_MONTHS = 13L

    /** Un trajet plus court n'est pas noté (déplacement dans la cour, manœuvre). */
    const val MIN_KM = 0.5

    /** Semaine en cours, du lundi à [today]. */
    fun week(trips: List<TripEntry>, today: LocalDate): TripTotals {
        val monday = today.with(DayOfWeek.MONDAY)
        return totals(trips.filter { !it.date.isBefore(monday) && !it.date.isAfter(today) })
    }

    /** Mois de [today]. */
    fun month(trips: List<TripEntry>, today: LocalDate): TripTotals =
        totals(trips.filter { it.date.year == today.year && it.date.month == today.month })

    fun totals(trips: List<TripEntry>): TripTotals = TripTotals(
        count = trips.size,
        km = trips.sumOf { it.km },
        minutes = trips.sumOf { it.minutes },
        liters = trips.mapNotNull { it.liters }.takeIf { it.isNotEmpty() }?.sum(),
        amount = trips.mapNotNull { it.amount }.takeIf { it.isNotEmpty() }?.sum(),
    )

    /** Date avant laquelle les trajets sont effacés. */
    fun oldest(today: LocalDate): LocalDate = today.minusMonths(KEEP_MONTHS)
}
