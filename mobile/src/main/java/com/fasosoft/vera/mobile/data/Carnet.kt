package com.fasosoft.vera.mobile.data

import com.fasosoft.vera.core.sync.TripData
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Niveau de départ du carnet (Dev Vera Mobile 0.14, planche MobileTrajetsReplis). */
internal enum class Level { MONTH, WEEK, DAY }

/**
 * Un mois, une semaine ou un jour du carnet : sa clé (gardée pour se souvenir de ce qui est ouvert,
 * « m:2026-12 », « w:2026-12-14 », « d:2026-12-15 »), son premier jour (null : date illisible) et ses
 * trajets, du plus récent au plus ancien.
 */
internal data class TripGroup(val key: String, val start: LocalDate?, val trips: List<TripData>) {
    val km: Double get() = trips.sumOf { it.km }
    val minutes: Int get() = trips.sumOf { it.minutes }
    val score: Double? get() = trips.mapNotNull { it.score }.takeIf { it.isNotEmpty() }?.average()
}

/**
 * Dev Vera Mobile, Vera Mobile 0.14 (planche MobileTrajetsReplis) : tout le carnet de trajets rangé
 * en mois, semaines (du lundi) et jours, du plus récent au plus ancien, avec les totaux de chaque
 * partie. Pur : pas d'Android, testé dans `CarnetTest`.
 */
internal object Carnet {
    private val MONTH_TITLE = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.FRENCH)
    private const val UNKNOWN = "?"

    fun months(trips: List<TripData>): List<TripGroup> = group(trips, "m") { it.withDayOfMonth(1) }

    fun weeks(trips: List<TripData>): List<TripGroup> = group(trips, "w") { it.with(DayOfWeek.MONDAY) }

    fun days(trips: List<TripData>): List<TripGroup> = group(trips, "d") { it }

    fun of(level: Level, trips: List<TripData>): List<TripGroup> = when (level) {
        Level.MONTH -> months(trips)
        Level.WEEK -> weeks(trips)
        Level.DAY -> days(trips)
    }

    /** Ouvert la première fois : le mois, la semaine et le jour d'aujourd'hui. */
    fun opened(today: LocalDate): Set<String> = setOf(
        "m:${today.withDayOfMonth(1)}",
        "w:${today.with(DayOfWeek.MONDAY)}",
        "d:$today",
    )

    /** « Décembre 2026 », « Semaine du 14 déc. », « Aujourd'hui », « Mardi 15 déc. ». */
    fun title(group: TripGroup, today: LocalDate): String {
        val start = group.start ?: return TripBook.title(null, today)
        return when (group.key.first()) {
            'm' -> MONTH_TITLE.format(start).replaceFirstChar { it.uppercase() }
            'w' -> "Semaine du ${Words.dayMonth(start)}"
            else -> TripBook.title(start, today)
        }
    }

    /** « 42 trajets · 14 h 20 · note 8,4 » (la note seulement si demandée et connue). */
    fun summary(group: TripGroup, withScore: Boolean): String {
        val count = group.trips.size
        val parts = mutableListOf(
            if (count == 1) "1 trajet" else "$count trajets",
            TripBook.duration(group.minutes),
        )
        if (withScore) group.score?.let { parts += "note ${Words.decimal(it)}" }
        return parts.joinToString(" · ")
    }

    /** « 612 km », « 30,5 km ». */
    fun km(group: TripGroup): String = if (group.km >= HUNDRED_KM) {
        "${Words.thousands(Math.round(group.km))} km"
    } else {
        "${Words.decimal(group.km)} km"
    }

    private fun group(trips: List<TripData>, prefix: String, start: (LocalDate) -> LocalDate): List<TripGroup> =
        trips.groupBy { Words.date(it.date)?.let(start) }
            .entries
            .sortedWith(compareByDescending(nullsFirst()) { it.key })
            .map { (first, list) ->
                TripGroup(
                    "$prefix:${first ?: UNKNOWN}",
                    first,
                    list.sortedWith(compareByDescending<TripData> { it.date }.thenByDescending { it.start }),
                )
            }

    private const val HUNDRED_KM = 100.0
}
