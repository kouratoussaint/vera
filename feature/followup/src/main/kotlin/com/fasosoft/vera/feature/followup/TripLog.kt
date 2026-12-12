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
    /** v0.29 : trajet professionnel ou personnel, null tant que le conducteur ne l'a pas dit. */
    val purpose: TripPurpose? = null,
    /** v0.60 : note de conduite sur 10 (bilan de fin de trajet), null pour un trajet sans bilan. */
    val score: Int? = null,
) {
    /** Heure d'arrivée, à la minute. */
    val end: LocalTime get() = start.plusMinutes(minutes.toLong())
}

/** Motif d'un trajet (v0.29), pour le bilan des kilomètres professionnels. */
enum class TripPurpose { PRO, PERSO }

/** Tri du carnet (v0.29) : jours les plus récents, les plus anciens, ou les plus chargés. */
enum class TripSort { RECENT, OLDEST, DISTANCE, DURATION, COST }

/** Un jour du carnet (v0.29) : ses trajets dans l'ordre de la journée et leur bilan. */
data class TripDay(val date: LocalDate, val trips: List<TripEntry>, val totals: TripTotals)

/** Bilan d'une période : nombre de trajets, distance, temps de route, carburant et coût connus. */
data class TripTotals(
    val count: Int,
    val km: Double,
    val minutes: Int,
    val liters: Double?,
    val amount: Int?,
    /** v0.29 : kilomètres des trajets marqués professionnels. */
    val proKm: Double = 0.0,
    /** v0.60 : note moyenne sur 10 des trajets notés, null s'il n'y en a aucun. */
    val score: Double? = null,
) {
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

    /** v0.29 : tous les trajets sont notés, dès 100 m ; en dessous, c'est le bruit du GPS. */
    const val MIN_KM = 0.1

    /** v0.29 : écart au plus entre deux trajets regroupés quand l'option est active (station, course). */
    const val SHORT_STOP_MINUTES = 10L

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
        proKm = trips.filter { it.purpose == TripPurpose.PRO }.sumOf { it.km },
        score = trips.mapNotNull { it.score }.takeIf { it.isNotEmpty() }?.average(),
    )

    /**
     * Carnet par jour (v0.29), trié selon [sort] ; dans un jour, les trajets suivent l'heure (du
     * plus récent au plus ancien, sauf pour [TripSort.OLDEST]). [mergeShortStops] : deux trajets
     * séparés de moins de [SHORT_STOP_MINUTES] n'en font qu'un.
     */
    fun days(trips: List<TripEntry>, sort: TripSort, mergeShortStops: Boolean): List<TripDay> {
        val shown = if (mergeShortStops) merged(trips) else trips
        val days = shown.groupBy { it.date }.map { (date, list) ->
            val ordered = list.sortedBy { it.start }.let { if (sort == TripSort.OLDEST) it else it.reversed() }
            TripDay(date, ordered, totals(list))
        }
        return when (sort) {
            TripSort.RECENT -> days.sortedByDescending { it.date }
            TripSort.OLDEST -> days.sortedBy { it.date }
            TripSort.DISTANCE -> days.sortedByDescending { it.totals.km }
            TripSort.DURATION -> days.sortedByDescending { it.totals.minutes }
            TripSort.COST -> days.sortedByDescending { it.totals.amount ?: 0 }
        }
    }

    /** Trajets d'un même jour séparés de moins de [SHORT_STOP_MINUTES] fondus en un seul. */
    fun merged(trips: List<TripEntry>): List<TripEntry> =
        trips.sortedWith(compareBy<TripEntry> { it.date }.thenBy { it.start }).fold(mutableListOf()) { out, trip ->
            val last = out.lastOrNull()
            if (last != null && last.shortStopBefore(trip)) out[out.lastIndex] = last.join(trip) else out += trip
            out
        }

    /** Kilomètres de chaque jour du mois de [today], jusqu'à [today] compris (graphique du carnet). */
    fun daily(trips: List<TripEntry>, today: LocalDate): List<Pair<LocalDate, Double>> {
        val first = today.withDayOfMonth(1)
        val byDay = trips.filter { !it.date.isBefore(first) && !it.date.isAfter(today) }
            .groupBy { it.date }.mapValues { (_, list) -> list.sumOf { it.km } }
        return (0 until today.dayOfMonth).map { first.plusDays(it.toLong()) }.map { it to (byDay[it] ?: 0.0) }
    }

    /** Date avant laquelle les trajets sont effacés. */
    fun oldest(today: LocalDate): LocalDate = today.minusMonths(KEEP_MONTHS)
}

/** Vrai si [next] part le même jour moins de [TripLog.SHORT_STOP_MINUTES] après l'arrivée de ce trajet. */
private fun TripEntry.shortStopBefore(next: TripEntry): Boolean =
    date == next.date && java.time.Duration.between(end, next.start).toMinutes() in 0..TripLog.SHORT_STOP_MINUTES

/** Deux trajets d'une même sortie : du départ du premier à l'arrivée du second. */
private fun TripEntry.join(next: TripEntry) = copy(
    minutes = java.time.Duration.between(start, next.end).toMinutes().toInt(),
    km = km + next.km,
    liters = sumOrNull(liters, next.liters),
    amount = if (amount == null && next.amount == null) null else (amount ?: 0) + (next.amount ?: 0),
    purpose = purpose ?: next.purpose,
    // v0.60 : la sortie garde la moins bonne note de ses deux trajets
    score = listOfNotNull(score, next.score).minOrNull(),
)

private fun sumOrNull(a: Double?, b: Double?) = if (a == null && b == null) null else (a ?: 0.0) + (b ?: 0.0)
