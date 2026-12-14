package com.fasosoft.vera.trips

import android.content.Context
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.followup.FuelSpeech
import com.fasosoft.vera.feature.followup.TripEntry
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Mots et nombres du carnet (v0.77 : partagés par la liste et le détail). */
internal object TripTexts {
    private val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)
    private val HOUR: DateTimeFormatter = DateTimeFormatter.ofPattern("HH'h'mm", Locale.FRENCH)
    private const val MINUTES_PER_HOUR = 60

    fun day(date: LocalDate): String = date.format(DAY).replaceFirstChar { it.uppercaseChar() }

    fun hours(context: Context, trip: TripEntry): String =
        context.getString(R.string.trips_span, trip.start.format(HOUR), trip.end.format(HOUR))

    fun km(value: Double): String = FuelSpeech.decimal(value)

    fun liters(context: Context, value: Double): String =
        context.getString(R.string.trips_liters, FuelSpeech.decimal(value))

    fun duration(context: Context, total: Int): String {
        val hours = total / MINUTES_PER_HOUR
        val rest = total % MINUTES_PER_HOUR
        return if (hours == 0) {
            context.getString(R.string.trips_minutes, rest)
        } else {
            context.getString(R.string.trips_hours, hours, rest)
        }
    }
}
