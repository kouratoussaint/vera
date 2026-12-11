package com.fasosoft.vera.feature.followup

import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Carnet de trajets en texte (v0.48), pour le PDF : un bilan, puis les trajets jour par jour,
 * du plus ancien au plus récent. Aucun lieu, comme le carnet lui-même.
 */
object TripsText {
    private val DAY = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH)
    private val HOUR = DateTimeFormatter.ofPattern("HH:mm")

    fun markdown(trips: List<TripEntry>, vehicle: String, period: String): String = buildString {
        appendLine("# Carnet de trajets — $vehicle")
        appendLine(period)
        val totals = TripLog.totals(trips)
        appendLine("## Bilan")
        appendLine("${totals.count} trajet(s), ${km(totals.km)}, ${duration(totals.minutes)}")
        if (totals.proKm > 0) appendLine("Dont ${km(totals.proKm)} professionnels")
        totals.liters?.let { appendLine("Carburant : ${decimal(it)} L") }
        totals.amount?.let { appendLine("Montant : ${grouped(it)} F") }
        trips.sortedWith(compareBy<TripEntry> { it.date }.thenBy { it.start })
            .groupBy { it.date }
            .forEach { (date, day) ->
                appendLine("## ${DAY.format(date).replaceFirstChar(Char::titlecase)}")
                day.forEach { appendLine(line(it)) }
            }
    }

    private fun line(trip: TripEntry): String = listOfNotNull(
        "${HOUR.format(trip.start)} → ${HOUR.format(trip.end)}",
        duration(trip.minutes),
        km(trip.km),
        trip.liters?.let { "${decimal(it)} L" },
        trip.amount?.let { "${grouped(it)} F" },
        when (trip.purpose) {
            TripPurpose.PRO -> "pro"
            TripPurpose.PERSO -> "perso"
            null -> null
        },
    ).joinToString("  ·  ")

    private fun km(value: Double) = "${decimal(value)} km"

    private fun duration(minutes: Int) = if (minutes < MINUTES_PER_HOUR) {
        "$minutes min"
    } else {
        "${minutes / MINUTES_PER_HOUR} h ${"%02d".format(minutes % MINUTES_PER_HOUR)}"
    }

    private fun decimal(value: Double) = String.format(Locale.FRENCH, "%.1f", value)

    private fun grouped(value: Int) =
        String.format(Locale.FRENCH, "%,d", value).replace('\u202F', ' ').replace('\u00A0', ' ')

    private const val MINUTES_PER_HOUR = 60
}
