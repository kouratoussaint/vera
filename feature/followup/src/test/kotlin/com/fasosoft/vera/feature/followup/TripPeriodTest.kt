package com.fasosoft.vera.feature.followup

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

/** v0.44 : envoi du carnet par période. */
class TripPeriodTest {
    private val today = LocalDate.of(2026, 1, 12)
    private fun trip(date: LocalDate) = TripEntry(date = date, start = LocalTime.NOON, minutes = 10, km = 5.0)
    private val trips = listOf(
        trip(LocalDate.of(2026, 1, 3)),
        trip(LocalDate.of(2025, 12, 31)),
        trip(LocalDate.of(2025, 12, 1)),
        trip(LocalDate.of(2025, 11, 30)),
    )

    @Test
    fun `this month, last month across the new year, everything`() {
        assertEquals(listOf(trips[0]), TripPeriod.THIS_MONTH.keep(trips, today))
        assertEquals(listOf(trips[1], trips[2]), TripPeriod.LAST_MONTH.keep(trips, today))
        assertEquals(trips, TripPeriod.ALL.keep(trips, today))
    }
}
