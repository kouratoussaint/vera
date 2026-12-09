package io.github.kouratoussaint.vera.feature.greeting

import org.junit.Assert.assertEquals
import org.junit.Test

class DayPeriodTest {
    @Test
    fun `chaque heure tombe dans la bonne periode`() {
        val expected = mapOf(
            0 to DayPeriod.NIGHT,
            4 to DayPeriod.NIGHT,
            5 to DayPeriod.MORNING,
            11 to DayPeriod.MORNING,
            12 to DayPeriod.AFTERNOON,
            17 to DayPeriod.AFTERNOON,
            18 to DayPeriod.EVENING,
            21 to DayPeriod.EVENING,
            22 to DayPeriod.NIGHT,
            23 to DayPeriod.NIGHT,
        )
        expected.forEach { (hour, period) -> assertEquals("heure $hour", period, DayPeriod.of(hour)) }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `une heure invalide est refusee`() {
        DayPeriod.of(24)
    }
}
