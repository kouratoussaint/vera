package com.fasosoft.vera.feature.followup

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

/** v0.29 : carnet par jour, tris, arrêts courts regroupés, kilomètres pro, graphique du mois. */
@Suppress("LongParameterList") // Fabrique de trajets d'exemple
class TripLogDaysTest {
    private val today = LocalDate.of(2026, 12, 10)
    private fun trip(
        day: LocalDate,
        h: Int,
        m: Int,
        minutes: Int,
        km: Double,
        amount: Int? = null,
        purpose: TripPurpose? = null,
    ) = TripEntry(
        date = day,
        start = LocalTime.of(h, m),
        minutes = minutes,
        km = km,
        amount = amount,
        purpose = purpose,
    )

    private val trips = listOf(
        trip(today, 7, 50, 20, 11.6, 700, TripPurpose.PRO),
        trip(today, 8, 15, 3, 0.4, 25),
        trip(today, 18, 0, 30, 15.0, 900, TripPurpose.PRO),
        trip(today.minusDays(1), 12, 0, 90, 102.5, 5000),
        trip(today.minusDays(3), 9, 0, 10, 2.0),
    )

    @Test
    fun `regroupe par jour et trie`() {
        val recent = TripLog.days(trips, TripSort.RECENT, mergeShortStops = false)
        assertEquals(listOf(today, today.minusDays(1), today.minusDays(3)), recent.map { it.date })
        assertEquals(
            listOf(LocalTime.of(18, 0), LocalTime.of(8, 15), LocalTime.of(7, 50)),
            recent[0].trips.map {
                it.start
            },
        )
        assertEquals(3, recent[0].totals.count)
        assertEquals(26.6, recent[0].totals.proKm, 0.001)
        assertEquals(
            listOf(today.minusDays(3), today.minusDays(1), today),
            TripLog.days(trips, TripSort.OLDEST, false).map {
                it.date
            },
        )
        assertEquals(today.minusDays(1), TripLog.days(trips, TripSort.DISTANCE, false).first().date)
        assertEquals(today.minusDays(1), TripLog.days(trips, TripSort.COST, false).first().date)
    }

    @Test
    fun `arrets courts regroupes`() {
        val day = TripLog.days(trips, TripSort.RECENT, mergeShortStops = true).first { it.date == today }
        // 7h50-8h10 puis 8h15-8h18 : une seule sortie de 7h50 à 8h18
        assertEquals(2, day.trips.size)
        val morning = day.trips.last()
        assertEquals(LocalTime.of(7, 50), morning.start)
        assertEquals(28, morning.minutes)
        assertEquals(12.0, morning.km, 0.001)
        assertEquals(725, morning.amount)
    }

    @Test
    fun `graphique du mois`() {
        val daily = TripLog.daily(trips, today)
        assertEquals(10, daily.size)
        assertEquals(27.0, daily.last().second, 0.001)
        assertEquals(0.0, daily.first().second, 0.001)
    }
}
