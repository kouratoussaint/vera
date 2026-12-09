package com.fasosoft.vera.feature.followup

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TripFuelTest {
    private val today = LocalDate.of(2026, 12, 9)
    private val fills = listOf(
        FuelFill(1, today.minusDays(10), 40_000, 30.0, 25_500),
        FuelFill(2, today.minusDays(3), 40_500, 40.0, 34_000),
    )

    @Test
    fun `estimated from the average consumption and the last price`() {
        // 8 L/100 km sur 25 km = 2 L ; 850 F/L → 1 700 F
        assertEquals(TripFuel(2.0, 1_700), TripFuel.estimate(25, null, fills, today))
    }

    @Test
    fun `measured by obd when available`() {
        assertEquals(TripFuel(1.5, 1_275), TripFuel.estimate(25, 1.5, fills, today))
        assertEquals(TripFuel(1.5, null), TripFuel.estimate(25, 1.5, emptyList(), today))
    }

    @Test
    fun `unknown without obd nor fills`() {
        assertNull(TripFuel.estimate(25, null, emptyList(), today))
        assertNull(TripFuel.estimate(25, 0.0, fills.take(1), today))
    }
}
