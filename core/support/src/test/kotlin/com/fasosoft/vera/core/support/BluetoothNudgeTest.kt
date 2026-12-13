package com.fasosoft.vera.core.support

import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BluetoothNudgeTest {
    private val today = LocalDate.of(2026, 12, 13)
    private val off = 1_000_000L
    private val later = off + BluetoothNudge.GRACE_MS

    @Test
    fun `dit une fois par jour quand le Bluetooth reste coupé avec un téléphone associé`() {
        assertTrue(BluetoothNudge.due(1, off, later, null, today))
        assertTrue(BluetoothNudge.due(2, off, later, today.minusDays(1), today))
        assertFalse(BluetoothNudge.due(1, off, later, today, today))
    }

    @Test
    fun `se tait au démarrage tant que le Bluetooth peut encore s'allumer`() {
        assertFalse(BluetoothNudge.due(1, off, later - 1, null, today))
    }

    @Test
    fun `se tait sans téléphone ou Bluetooth allumé`() {
        assertFalse(BluetoothNudge.due(0, off, later, null, today))
        assertFalse(BluetoothNudge.due(1, null, later, null, today))
    }

    @Test
    fun `la phrase donne la commande à dire`() {
        assertTrue("allume le Bluetooth" in BluetoothNudge.SENTENCE)
    }
}
