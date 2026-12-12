package com.fasosoft.vera.feature.followup

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TripLogTest {
    // Jeudi 10 décembre 2026
    private val today = LocalDate.of(2026, 12, 10)
    private val trips = listOf(
        TripEntry(1, LocalDate.of(2026, 11, 30), LocalTime.of(7, 40), 35, 18.2, 1.6, 1_200),
        TripEntry(2, LocalDate.of(2026, 12, 7), LocalTime.of(8, 5), 25, 12.4, null, null),
        TripEntry(3, LocalDate.of(2026, 12, 9), LocalTime.of(17, 30), 50, 41.0, 3.1, 2_350),
        TripEntry(4, LocalDate.of(2026, 12, 10), LocalTime.of(7, 55), 20, 11.6, 0.9, 675),
    )

    @Test
    fun `week starts on monday`() {
        val week = TripLog.week(trips, today)
        assertEquals(3, week.count)
        assertEquals(65.0, week.km, 0.001)
        assertEquals(95, week.minutes)
        assertEquals(4.0, week.liters!!, 0.001)
        assertEquals(3_025, week.amount)
        assertEquals(41, week.averageKmh)
    }

    @Test
    fun `week score is the average of scored trips`() {
        assertNull(TripLog.week(trips, today).score)
        val scored = trips.mapIndexed { index, trip -> if (index >= 2) trip.copy(score = 7 + index) else trip }
        // Trajets 3 (9) et 4 (10) notés dans la semaine, le 2 sans note
        assertEquals(9.5, TripLog.week(scored, today).score!!, 0.001)
    }

    @Test
    fun `month keeps only december`() {
        val month = TripLog.month(trips, today)
        assertEquals(3, month.count)
        assertEquals(TripLog.week(trips, today), month)
        assertEquals(4, TripLog.totals(trips).count)
    }

    @Test
    fun `empty periods have no fuel and no speed`() {
        val none = TripLog.week(emptyList(), today)
        assertEquals(0, none.count)
        assertNull(none.liters)
        assertNull(none.amount)
        assertNull(none.averageKmh)
    }

    @Test
    fun `thirteen months are kept`() {
        assertEquals(LocalDate.of(2025, 11, 10), TripLog.oldest(today))
    }
}
