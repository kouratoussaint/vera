package com.fasosoft.vera.feature.followup

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** v0.44 : jauge d'usure d'un entretien à l'écran Suivi. */
class TaskWearTest {
    private val today = LocalDate.of(2026, 12, 9)
    private val oil = MaintenanceTask("vidange", "Vidange", "la vidange", intervalKm = 5000, intervalMonths = 6)

    @Test
    fun `no wear when never done`() {
        assertNull(FollowUpPlanner.status(oil, 45_000, today).wear)
    }

    @Test
    fun `wear follows kilometers`() {
        val status = FollowUpPlanner.status(oil.copy(lastKm = 40_000), 42_500, today)
        assertEquals(0.5, status.wear!!, 1e-9)
    }

    @Test
    fun `the most advanced of kilometers and months wins`() {
        val done = oil.copy(lastKm = 40_000, lastDate = today.minusMonths(6))
        assertEquals(1.0, FollowUpPlanner.status(done, 41_000, today).wear!!, 1e-9)
    }

    @Test
    fun `overdue goes past one and fresh starts at zero`() {
        val done = oil.copy(lastKm = 40_000)
        assertEquals(1.1, FollowUpPlanner.status(done, 45_500, today).wear!!, 1e-9)
        assertEquals(0.0, FollowUpPlanner.status(done, 40_000, today).wear!!, 1e-9)
    }
}
