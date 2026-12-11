package com.fasosoft.vera.core.support

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InputGuardTest {
    @Test
    fun `un texte trop long est coupé à 200 caractères`() {
        val long = "a".repeat(5_000)
        assertEquals(InputGuard.MAX_TEXT, InputGuard.text(long)?.length)
    }

    @Test
    fun `les caractères de contrôle sont retirés et un texte vide devient null`() {
        assertEquals("Titre", InputGuard.text("  Ti\u0000tre\n "))
        assertNull(InputGuard.text("   "))
        assertNull(InputGuard.text("\u0007"))
        assertNull(InputGuard.text(null))
    }

    @Test
    fun `les chaînes et entiers d'un message sont bornés en nombre`() {
        val strings = Array<String?>(50) { "x".repeat(500) }
        val bounded = InputGuard.strings(strings)!!
        assertEquals(InputGuard.MAX_STRINGS, bounded.size)
        assertTrue(bounded.all { it!!.length == InputGuard.MAX_TEXT })
        assertArrayEquals(arrayOf("0", null, ""), InputGuard.strings(arrayOf("0", null, " ")))
        assertEquals(InputGuard.MAX_INTS, InputGuard.ints(IntArray(100))!!.size)
        assertNull(InputGuard.strings(null))
        assertNull(InputGuard.ints(null))
    }

    @Test
    fun `une durée reste entre 0 et 24 h`() {
        assertEquals(0L, InputGuard.millis(-5))
        assertEquals(1_000L, InputGuard.millis(1_000))
        assertEquals(InputGuard.MAX_MEDIA_MS, InputGuard.millis(Long.MAX_VALUE))
    }

    @Test
    fun `un rythme anormal est ignoré jusqu'à la fenêtre suivante`() {
        val gate = RateGate(maxPerWindow = 3, windowMs = 1_000)
        assertTrue(gate.allow(0))
        assertTrue(gate.allow(10))
        assertTrue(gate.allow(20))
        assertFalse(gate.allow(30))
        assertFalse(gate.allow(999))
        assertEquals(2L, gate.dropped)
        assertTrue(gate.allow(1_000))
    }

    @Test
    fun `une horloge qui recule ouvre une nouvelle fenêtre`() {
        val gate = RateGate(maxPerWindow = 1, windowMs = 1_000)
        assertTrue(gate.allow(5_000))
        assertFalse(gate.allow(5_001))
        assertTrue(gate.allow(10))
    }
}
