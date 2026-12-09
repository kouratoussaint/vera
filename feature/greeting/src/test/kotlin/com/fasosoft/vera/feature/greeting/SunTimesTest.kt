package com.fasosoft.vera.feature.greeting

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SunTimesTest {
    private val ouaga = 12.3714 to -1.5197

    private fun close(expected: String, actual: Instant) {
        val gap = Duration.between(Instant.parse(expected), actual).abs()
        assertTrue("$actual ≠ $expected", gap <= Duration.ofMinutes(5))
    }

    /** Valeurs de référence calculées par la bibliothèque astral (Python), à 5 minutes près. */
    @Test
    fun `ouagadougou in december and june`() {
        val (rise, set) = SunTimes.of(LocalDate.of(2026, 12, 9), ouaga.first, ouaga.second)!!
        close("2026-12-09T06:15:58Z", rise)
        close("2026-12-09T17:40:49Z", set)
        val (juneRise, juneSet) = SunTimes.of(LocalDate.of(2026, 6, 21), ouaga.first, ouaga.second)!!
        close("2026-06-21T05:42:28Z", juneRise)
        close("2026-06-21T18:33:19Z", juneSet)
    }

    @Test
    fun `day and night`() {
        assertTrue(SunTimes.isDay(Instant.parse("2026-12-09T12:00:00Z"), ouaga.first, ouaga.second))
        assertFalse(SunTimes.isDay(Instant.parse("2026-12-09T05:30:00Z"), ouaga.first, ouaga.second))
        assertFalse(SunTimes.isDay(Instant.parse("2026-12-09T19:00:00Z"), ouaga.first, ouaga.second))
    }

    @Test
    fun `polar day and night`() {
        assertNull(SunTimes.of(LocalDate.of(2026, 6, 21), 78.0, 15.0))
        assertTrue(SunTimes.isDay(Instant.parse("2026-06-21T00:00:00Z"), 78.0, 15.0))
        assertFalse(SunTimes.isDay(Instant.parse("2026-12-21T12:00:00Z"), 78.0, 15.0))
    }
}
