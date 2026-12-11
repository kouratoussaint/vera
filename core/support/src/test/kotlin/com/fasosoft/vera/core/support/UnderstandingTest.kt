package com.fasosoft.vera.core.support

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnderstandingTest {
    @Test
    fun `le taux compte les phrases comprises`() {
        assertNull(Understanding().rate)
        assertEquals("aucune phrase encore", Understanding().summary())
        val stats = (1..8).fold(Understanding()) { s, i -> s.record(understood = i % 4 != 0) }
        assertEquals(75, stats.rate)
        assertEquals("75 % comprises (8 phrases, 2 non comprises)", stats.summary())
        assertEquals("0 % comprises (1 phrase, 1 non comprise)", Understanding().record(false).summary())
    }

    @Test
    fun `seules les phrases non comprises sont gardées, les 20 dernières, la plus récente d'abord`() {
        var stats = Understanding().record(true, "quelle heure est-il")
        assertTrue(stats.recent.isEmpty())
        repeat(25) { stats = stats.record(false, "phrase $it") }
        assertEquals(Understanding.KEPT, stats.recent.size)
        assertEquals("phrase 24", stats.recent.first())
        assertEquals("phrase 5", stats.recent.last())
    }

    @Test
    fun `sans l'option, aucun texte n'est gardé`() {
        val stats = Understanding().record(false, null).record(false, " ")
        assertTrue(stats.recent.isEmpty())
        assertEquals(2, stats.missed)
    }
}
