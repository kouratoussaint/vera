package com.fasosoft.vera.feature.followup

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FollowUpPlannerTest {
    private val today = LocalDate.of(2026, 12, 9)
    private val oil = MaintenanceTask("vidange", "Vidange", "la vidange", intervalKm = 5000, intervalMonths = 6)

    @Test
    fun `unknown when never done`() {
        assertEquals(Urgency.UNKNOWN, FollowUpPlanner.status(oil, 45_000, today).urgency)
    }

    @Test
    fun `urgency follows remaining kilometers`() {
        val done = oil.copy(lastKm = 40_000)
        assertEquals(Urgency.OK, FollowUpPlanner.status(done, 44_000, today).urgency)
        assertEquals(Urgency.SOON, FollowUpPlanner.status(done, 44_500, today).urgency)
        assertEquals(Urgency.DUE, FollowUpPlanner.status(done, 45_000, today).urgency)
        assertEquals(-200, FollowUpPlanner.status(done, 45_200, today).remainingKm)
    }

    @Test
    fun `kilometers unknown without odometer`() {
        val status = FollowUpPlanner.status(oil.copy(lastKm = 40_000), null, today)
        assertNull(status.remainingKm)
        assertEquals(Urgency.UNKNOWN, status.urgency)
    }

    @Test
    fun `urgency follows remaining days`() {
        val done = oil.copy(lastDate = today.minusMonths(6).plusDays(10))
        val status = FollowUpPlanner.status(done, null, today)
        assertEquals(10L, status.remainingDays)
        assertEquals(Urgency.SOON, status.urgency)
        assertFalse(status.drivenByKm)
    }

    @Test
    fun `the most pressing of kilometers and days wins`() {
        val done = oil.copy(lastKm = 40_000, lastDate = today.minusMonths(7))
        val status = FollowUpPlanner.status(done, 41_000, today)
        assertEquals(Urgency.DUE, status.urgency)
        assertFalse(status.drivenByKm)
        val byKm = FollowUpPlanner.status(oil.copy(lastKm = 40_000, lastDate = today), 44_800, today)
        assertTrue(byKm.drivenByKm)
    }

    @Test
    fun `deadline urgency`() {
        val insurance = Deadline("assurance", "Assurance", "l'assurance")
        assertEquals(Urgency.UNKNOWN, FollowUpPlanner.status(insurance, today).urgency)
        assertEquals(Urgency.OK, FollowUpPlanner.status(insurance.copy(dueDate = today.plusDays(16)), today).urgency)
        assertEquals(Urgency.SOON, FollowUpPlanner.status(insurance.copy(dueDate = today.plusDays(15)), today).urgency)
        assertEquals(Urgency.DUE, FollowUpPlanner.status(insurance.copy(dueDate = today), today).urgency)
    }

    @Test
    fun `done resets the next due point`() {
        val done = oil.copy(lastKm = 40_000).doneAt(45_100, today)
        assertEquals(50_100, done.dueKm)
        assertEquals(today.plusMonths(6), done.dueDate)
        assertNull(oil.doneAt(null, today).dueKm)
    }

    @Test
    fun `odometer adds gps distance and resets on correction`() {
        val odometer = Odometer(45_000, today).plus(1_499_000.0)
        assertEquals(46_499, odometer.estimateKm)
        assertEquals(1_499, odometer.gpsKm)
        assertEquals(50_000, odometer.corrected(50_000, today).estimateKm)
        assertNull(Odometer().plus(5_000.0).estimateKm)
    }

    @Test
    fun `catalog gives defaults`() {
        val catalog = FollowUpCatalog.loadFrench()
        val tasks = catalog.defaultTasks()
        assertEquals("vidange", tasks.first().id)
        assertEquals(5000, tasks.first().intervalKm)
        assertEquals(listOf("assurance", "visite-technique"), catalog.defaultDeadlines().map { it.id })
        assertTrue(FollowUp(tasks = tasks, deadlines = catalog.defaultDeadlines()).isEmpty)
    }
}
