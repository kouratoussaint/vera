package com.fasosoft.vera.core.support

import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PacedOutputTest {
    private val pauses = mutableListOf<Long>()

    private fun data(size: Int) = ByteArray(size) { (it % 251).toByte() }

    @Test
    fun `sans boîtier OBD en Wi-Fi tout part d'un coup`() {
        val sink = ByteArrayOutputStream()
        val output = PacedOutput(sink, { false }, { pauses += it })
        val bytes = data(100_000)
        output.write(bytes)
        assertArrayEquals(bytes, sink.toByteArray())
        assertTrue(pauses.isEmpty())
        assertFalse(output.wasPaced)
        assertEquals(100_000L, output.written)
    }

    @Test
    fun `avec le boîtier en Wi-Fi un gros envoi part par tranches espacées et intactes`() {
        val sink = ByteArrayOutputStream()
        val output = PacedOutput(sink, { true }, { pauses += it })
        val bytes = data(PacedOutput.SLICE * 10 + 500)
        output.write(bytes)
        assertArrayEquals(bytes, sink.toByteArray())
        assertEquals(10, pauses.size)
        assertTrue(pauses.all { it == PacedOutput.PAUSE_MS })
        assertTrue(output.wasPaced)
    }

    @Test
    fun `les petits messages ne sont pas retardés et comptent pour la tranche suivante`() {
        val sink = ByteArrayOutputStream()
        val output = PacedOutput(sink, { true }, { pauses += it })
        repeat(3) { output.write(data(100)) }
        assertTrue(pauses.isEmpty())
        output.write(data(PacedOutput.SLICE - 300))
        assertEquals(1, pauses.size)
        output.write(7)
        assertEquals(PacedOutput.SLICE.toLong() + 1, output.written)
    }
}
