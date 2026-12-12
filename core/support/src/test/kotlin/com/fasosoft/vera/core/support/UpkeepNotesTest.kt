package com.fasosoft.vera.core.support

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpkeepNotesTest {
    private val today = LocalDate.of(2026, 12, 12)

    @Test
    fun `drive reminder after seven days once a day`() {
        assertFalse(UpkeepNotes.driveDue(true, today.minusDays(6), null, today))
        assertTrue(UpkeepNotes.driveDue(true, today.minusDays(7), null, today))
        assertFalse(UpkeepNotes.driveDue(true, today.minusDays(9), today, today))
        assertTrue(UpkeepNotes.driveDue(true, null, today.minusDays(1), today))
        assertFalse(UpkeepNotes.driveDue(false, null, null, today))
    }

    @Test
    fun `drive sentence names the way out`() {
        assertEquals(
            "Ta dernière sauvegarde sur Google Drive date de 9 jours. " +
                "Internet est coupé : autorise-le dans Réglages, Internet et mises à jour.",
            UpkeepNotes.driveSentence(today.minusDays(9), today, internet = false),
        )
        assertTrue(UpkeepNotes.driveSentence(null, today, internet = true).startsWith("Rien n'est encore parti"))
    }

    @Test
    fun `ago in words`() {
        assertEquals("aujourd'hui", UpkeepNotes.ago(0))
        assertEquals("hier", UpkeepNotes.ago(1))
        assertEquals("il y a 9 jours", UpkeepNotes.ago(9))
        assertNull(UpkeepNotes.daysSince(null, today))
    }

    @Test
    fun `problems are listed`() {
        assertNull(UpkeepNotes.problemsSentence(emptyList()))
        assertEquals(
            "Point à régler, signalé aux contrôles : pression des pneus.",
            UpkeepNotes.problemsSentence(listOf("Pression des pneus")),
        )
        assertEquals(
            "Points à régler, signalé aux contrôles : pression des pneus, huile moteur et feux stop.",
            UpkeepNotes.problemsSentence(listOf("Pression des pneus", "Huile moteur", "Feux stop")),
        )
    }
}
