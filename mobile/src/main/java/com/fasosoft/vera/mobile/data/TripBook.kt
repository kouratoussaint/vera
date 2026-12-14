package com.fasosoft.vera.mobile.data

import com.fasosoft.vera.core.sync.TripData
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Trajets d'un jour, sous leur titre (« Aujourd'hui », « Hier », « lundi 8 déc. »). */
internal data class TripDay(val title: String, val trips: List<TripData>)

/** Carte « Cette semaine » (maquette MobileTrajets). */
internal data class TripWeek(
    val km: Double,
    val proKm: Double,
    val score: Double?,
    val count: Int = 0,
    val minutes: Int = 0,
)

/** Le carnet de trajets copié de Vera, jour par jour (maquette MobileTrajets). */
internal object TripBook {
    private val HOUR = DateTimeFormatter.ofPattern("HH:mm")
    const val PRO = "PRO"
    const val PERSO = "PERSO"
    private const val HOUR_MINUTES = 60

    /** Depuis lundi. */
    fun week(trips: List<TripData>, today: LocalDate): TripWeek {
        val monday = today.with(DayOfWeek.MONDAY)
        val week = trips.filter { trip ->
            Words.date(trip.date)?.let { !it.isBefore(monday) && !it.isAfter(today) } ==
                true
        }
        val scores = week.mapNotNull { it.score }
        return TripWeek(
            km = week.sumOf { it.km },
            proKm = week.filter { it.purpose == PRO }.sumOf { it.km },
            score = scores.takeIf { it.isNotEmpty() }?.average(),
            count = week.size,
            minutes = week.sumOf { it.minutes },
        )
    }

    /** Les [limit] jours les plus récents qui ont des trajets, du plus récent au plus ancien. */
    fun days(trips: List<TripData>, today: LocalDate, limit: Int): List<TripDay> = trips
        .groupBy { it.date }
        .entries
        .sortedByDescending { it.key }
        .take(limit)
        .map { (date, list) -> TripDay(title(Words.date(date), today), list.sortedByDescending { it.start }) }

    /** « 18:12 → 18:36 · 24 min ». */
    /** « 45 min », « 1 h 05 » (0.13). */
    fun duration(minutes: Int): String = if (minutes < HOUR_MINUTES) {
        "$minutes min"
    } else {
        "${minutes / HOUR_MINUTES} h ${"%02d".format(minutes % HOUR_MINUTES)}"
    }

    fun times(trip: TripData): String {
        val start = runCatching { LocalTime.parse(trip.start) }.getOrNull()
        val end = start?.plusMinutes(trip.minutes.toLong())?.format(HOUR)
        return if (end != null) "${trip.start} → $end · ${trip.minutes} min" else "${trip.minutes} min"
    }

    fun title(date: LocalDate?, today: LocalDate): String = when (date) {
        null -> "Date inconnue"
        today -> "Aujourd’hui"
        today.minusDays(1) -> "Hier"
        else -> Words.weekday(date).replaceFirstChar { it.uppercase() }
    }
}
