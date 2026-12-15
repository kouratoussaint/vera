package com.fasosoft.vera.core.sync

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Vera 0.82 (demande 4) : historique des entretiens faits, envoyé avec chaque entretien. */
class DoneHistoryTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `un entretien fait trois fois donne trois lignes dans l'ordre`() {
        val rows = listOf(
            "vidange" to DoneData("2026-12-01", 120_000),
            "pneus" to DoneData("2026-11-20"),
            "vidange" to DoneData("2026-06-01", 112_000),
            "vidange" to DoneData("2025-12-01", 104_000),
        )
        val history = DoneHistory.byTask(rows)
        assertEquals(listOf(120_000, 112_000, 104_000), history.getValue("vidange").map { it.km })
        assertEquals(listOf(DoneData("2026-11-20")), history.getValue("pneus"))
    }

    @Test
    fun `vingt lignes au plus par entretien, les plus recentes`() {
        val rows = (0 until 30).map { "vidange" to DoneData("2026-01-01", 100_000 - it) }
        val kept = DoneHistory.byTask(rows).getValue("vidange")
        assertEquals(DoneHistory.MAX, kept.size)
        assertEquals(100_000, kept.first().km)
    }

    @Test
    fun `TaskData d'avant et d'apres se relisent des deux cotes`() {
        val old = """{"id":"vidange","name":"Vidange","lastKm":120000}"""
        assertTrue(json.decodeFromString(TaskData.serializer(), old).history.isEmpty())
        val full = TaskData("vidange", "Vidange", lastKm = 120_000, history = listOf(DoneData("2026-12-01", 120_000)))
        val text = json.encodeToString(TaskData.serializer(), full)
        assertEquals(full, json.decodeFromString(TaskData.serializer(), text))
        assertEquals("Vidange", json.decodeFromString(OldTask.serializer(), text).name)
    }

    @Test
    fun `l'historique ne change pas l'empreinte de conflit`() {
        val task = TaskData("vidange", "Vidange", 10_000, 12, 120_000, "2026-12-01")
        val before = SyncItem.of(SyncSections.TASK + "vidange", task, TaskData.serializer())
        val after = SyncItem.of(
            SyncSections.TASK + "vidange",
            task.copy(history = listOf(DoneData("2026-12-01", 120_000), DoneData("2026-06-01", 112_000))),
            TaskData.serializer(),
        )
        assertTrue(before.hash != after.hash)
        assertEquals(ChangeCheck.basisOf(before), ChangeCheck.basisOf(after))
    }

    /** Ce que lit un téléphone d'avant la demande 4. */
    @Serializable
    private data class OldTask(val id: String, val name: String, val lastKm: Int? = null)
}
