package com.fasosoft.vera.core.support

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklyChecksTest {
    private val today = LocalDate.of(2026, 12, 12)

    @Test
    fun `due every seven days, reminded once a day`() {
        assertTrue(WeeklyChecks.due(null, today))
        assertFalse(WeeklyChecks.due(today.minusDays(6), today))
        assertTrue(WeeklyChecks.due(today.minusDays(7), today))
        assertTrue(WeeklyChecks.remindToday(today.minusDays(8), today.minusDays(1), today))
        assertFalse(WeeklyChecks.remindToday(today.minusDays(8), today, today))
        assertFalse(WeeklyChecks.remindToday(today.minusDays(2), null, today))
        assertEquals(5L, WeeklyChecks.daysLeft(today.minusDays(2), today))
        assertEquals(0L, WeeklyChecks.daysLeft(null, today))
    }
}
