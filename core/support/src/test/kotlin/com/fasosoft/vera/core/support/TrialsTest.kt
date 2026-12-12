package com.fasosoft.vera.core.support

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.40 : essais sur l'autoradio et stabilité. */
class TrialsTest {
    @Test
    fun `thirty distinct trials`() {
        assertEquals(53, Trials.all.size)
        assertEquals(53, Trials.all.map { it.id }.toSet().size)
    }

    @Test
    fun `results survive storage and fill the report`() {
        val results = mapOf("son" to TrialResult.OK, "muet" to TrialResult.PROBLEM)
        assertEquals(results, Trials.decode(Trials.encode(results)))
        val counts = Trials.counts(results)
        assertEquals(1, counts[TrialResult.OK])
        assertEquals(1, counts[TrialResult.PROBLEM])
        assertEquals(51, counts[TrialResult.TODO])
        val report = Trials.report(results)
        assertTrue(report.contains("1 OK, 1 problème(s), 51 à faire."))
        assertTrue(report.contains("| v0.33 | Couper et remettre le son | **Problème** |"))
        assertEquals(emptyMap<String, TrialResult>(), Trials.decode("n'importe quoi;son=PEUT-ETRE"))
    }

    @Test
    fun `stability summary`() {
        val since = Instant.parse("2026-12-01T08:00:00Z")
        val now = Instant.parse("2026-12-11T08:00:00Z")
        val crash = Instant.parse("2026-12-04T08:00:00Z")
        val starts = listOf(since, crash, Instant.parse("2026-12-10T07:00:00Z"))
        assertEquals(
            "1 plantage en 10 jours, 7 jours sans plantage, 3 démarrage(s) de Vera",
            Stability(listOf(crash), starts, since).summary(now),
        )
        assertEquals(
            "aucun plantage en 10 jours, 10 jours sans plantage, 0 démarrage(s) de Vera",
            Stability(emptyList(), emptyList(), since).summary(now),
        )
    }
}
