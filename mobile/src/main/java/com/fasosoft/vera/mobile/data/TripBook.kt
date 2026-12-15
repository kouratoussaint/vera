package com.fasosoft.vera.mobile.data

import com.fasosoft.vera.core.sync.TripData
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Mots du carnet de trajets (maquette MobileTrajets) ; le rangement en mois, semaines et jours est
 * dans [Carnet] (0.14).
 */
internal object TripBook {
    private val HOUR = DateTimeFormatter.ofPattern("HH:mm")
    private const val HOUR_MINUTES = 60

    /** « 45 min », « 1 h 05 » (0.13). */
    fun duration(minutes: Int): String = if (minutes < HOUR_MINUTES) {
        "$minutes min"
    } else {
        "${minutes / HOUR_MINUTES} h ${"%02d".format(minutes % HOUR_MINUTES)}"
    }

    /** « 18:12 → 18:36 · 24 min ». */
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
