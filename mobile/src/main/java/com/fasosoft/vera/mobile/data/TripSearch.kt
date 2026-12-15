package com.fasosoft.vera.mobile.data

import com.fasosoft.vera.core.sync.TripData
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Pastilles de la recherche : longs trajets, note basse, le soir, ce mois-ci. */
internal enum class TripFilter { LONG, LOW, EVENING, MONTH }

/**
 * Dev Vera Mobile, Vera Mobile 0.19 (planche MobileRechercheHistorique) : chercher dans tout le
 * carnet. Le texte peut dire une distance (« 50 km » : 50 km et plus), une heure de départ
 * (« 18 h ») et, pour le reste, un jour, un mois ou une année (« lundi », « 14 déc. », « 14/12 »,
 * « novembre 2026 », dans n'importe quel ordre) ; les pastilles s'ajoutent. Sans accents ni majuscules.
 */
internal object TripSearch {
    const val LONG_KM = 50.0
    const val LOW_SCORE = 6
    const val EVENING_HOUR = 19
    private val KM = Regex("""(\d+(?:[.,]\d+)?)\s*km""")
    private val HOUR = Regex("""\b(\d{1,2})\s*h(\d{2})?\b""")
    private val TEXT = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy dd/MM d/M", Locale.FRENCH)

    fun find(trips: List<TripData>, query: String, filters: Set<TripFilter>, today: LocalDate): List<TripData> {
        val wanted = Query.of(query)
        return trips.filter { trip -> wanted.matches(trip) && filters.all { passes(trip, it, today) } }
    }

    private fun passes(trip: TripData, filter: TripFilter, today: LocalDate): Boolean = when (filter) {
        TripFilter.LONG -> trip.km >= LONG_KM
        TripFilter.LOW -> (trip.score ?: Int.MAX_VALUE) <= LOW_SCORE
        TripFilter.EVENING -> hour(trip) >= EVENING_HOUR
        TripFilter.MONTH -> Words.date(trip.date)?.withDayOfMonth(1) == today.withDayOfMonth(1)
    }

    private fun hour(trip: TripData): Int = trip.start.substringBefore(':').toIntOrNull() ?: -1

    /** « lundi 14 decembre 2026 14/12 14/12 » : ce qu'un jour peut dire, sans accents. */
    fun text(date: LocalDate): String = normalize(TEXT.format(date))

    fun normalize(text: String): String = Normalizer.normalize(text.lowercase(Locale.FRENCH), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace("1er", "1")
        .replace(".", " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    /** La recherche lue : distance minimale, heure de départ, et le reste à trouver dans la date. */
    private class Query(val km: Double?, val hour: Int?, val words: String) {
        fun matches(trip: TripData): Boolean {
            val date = Words.date(trip.date)
            val dayOk = words.isEmpty() || (date != null && day(text(date).split(' ')))
            return (km == null || trip.km >= km) && (hour == null || hour(trip) == hour) && dayOk
        }

        /** Chaque mot cherché : un nombre ou une date exacts (« 14 », « 14/12 »), un nom par son début (« dec »). */
        private fun day(known: List<String>): Boolean = words.split(' ').all { word ->
            if (word.first().isDigit()) word in known else known.any { it.startsWith(word) }
        }

        companion object {
            fun of(query: String): Query {
                var rest = normalize(query)
                val km = KM.find(rest)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
                rest = KM.replace(rest, " ")
                val hour = HOUR.find(rest)?.groupValues?.get(1)?.toIntOrNull()
                rest = HOUR.replace(rest, " ")
                return Query(km, hour, normalize(rest))
            }
        }
    }
}
