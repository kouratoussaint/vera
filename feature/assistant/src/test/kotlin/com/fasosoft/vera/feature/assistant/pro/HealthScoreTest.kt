package com.fasosoft.vera.feature.assistant.pro

import com.fasosoft.vera.feature.followup.Deadline
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.followup.MaintenanceTask
import com.fasosoft.vera.feature.followup.Odometer
import com.fasosoft.vera.feature.obd.EngineReadings
import com.fasosoft.vera.feature.obd.ObdSnapshot
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthScoreTest {
    private val today = LocalDate.of(2026, 12, 9)
    private val speech = ProSpeech.french()
    private val oil = MaintenanceTask("vidange", "Vidange", "la vidange", intervalKm = 5_000, lastKm = 40_000)
    private val belt = MaintenanceTask("courroie", "Courroie", "la courroie", intervalKm = 60_000, lastKm = 0)
    private val insurance = Deadline("assurance", "Assurance", "l'assurance", today.minusDays(2))
    private val inspection = Deadline("visite-technique", "Visite technique", "la visite technique", today.plusDays(10))

    @Test
    fun `nothing to report gives 100`() {
        val report = HealthScore.compute(FollowUp(), ObdSnapshot(), today)
        assertEquals(HealthReport(100, emptyList(), engineRead = false), report)
        assertEquals("Santé de la voiture : 100 sur 100, rien à signaler.", speech.health(report))
    }

    @Test
    fun `carnet issues are ranked by weight`() {
        // Vidange dépassée (prévue à 45 000), courroie dans 300 km, assurance dépassée, visite dans 10 jours
        val followUp = FollowUp(Odometer(59_700, today), listOf(oil, belt), listOf(insurance, inspection))
        val report = HealthScore.compute(followUp, ObdSnapshot(), today)
        assertEquals(100 - 15 - 5 - 20 - 5, report.score)
        assertEquals(
            listOf(
                HealthIssue.Kind.DEADLINE_DUE,
                HealthIssue.Kind.TASK_DUE,
                HealthIssue.Kind.TASK_SOON,
                HealthIssue.Kind.DEADLINE_SOON,
            ),
            report.issues.map { it.kind },
        )
        assertEquals(
            "Santé de la voiture : 55 sur 100. À voir : l'assurance à renouveler, la vidange à faire et " +
                "la courroie à prévoir.",
            speech.health(report),
        )
    }

    @Test
    fun `engine issues only count when the obd box is connected`() {
        val hot = EngineReadings(coolantC = 108, rpm = 900, speedKmh = 0, voltage = 12.6)
        val obd = ObdSnapshot(connected = true, readings = hot, codes = listOf("P0301"), milOn = true)
        val report = HealthScore.compute(FollowUp(), obd, today)
        assertTrue(report.engineRead)
        // Code 10, voyant 10, batterie sous 13,2 V moteur tournant 10, surchauffe 20
        assertEquals(50, report.score)
        assertEquals(
            "Santé de la voiture : 50 sur 100. À voir : le moteur trop chaud, un code défaut et " +
                "le voyant moteur allumé.",
            speech.health(report),
        )
        assertFalse(HealthScore.compute(FollowUp(), obd.copy(connected = false), today).engineRead)
        assertEquals(100, HealthScore.compute(FollowUp(), obd.copy(connected = false), today).score)
    }

    @Test
    fun `codes are capped and the score never goes below zero`() {
        val codes = List(5) { "P030$it" }
        val parked = EngineReadings(coolantC = 90, rpm = null, speedKmh = null, voltage = 11.8)
        val report = HealthScore.compute(FollowUp(), ObdSnapshot(true, parked, codes), today)
        assertEquals(100 - 30 - 10, report.score)
        assertEquals(
            "Santé de la voiture : 60 sur 100. À voir : 5 codes défaut et la batterie faible.",
            speech.health(report),
        )
        val many = List(8) { insurance.copy(id = "d$it") }
        assertEquals(0, HealthScore.compute(FollowUp(deadlines = many), ObdSnapshot(), today).score)
    }
}
