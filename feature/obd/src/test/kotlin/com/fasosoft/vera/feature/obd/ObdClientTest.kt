package com.fasosoft.vera.feature.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Faux boîtier ELM327 : une réponse par commande, comme une voiture à l'arrêt moteur tournant. */
class ObdClientTest {
    private val sent = mutableListOf<String>()

    private fun client(answers: Map<String, String>) = ObdClient { command ->
        sent.add(command)
        answers[command] ?: "?\r\r>"
    }

    private val car = mapOf(
        "ATZ" to "\r\rELM327 v1.5\r\r>",
        "0100" to "SEARCHING...\r4100BE3EB811\r\r>",
        "0105" to "41057B\r\r>",
        "010C" to "410C0D48\r\r>",
        "010D" to "410D00\r\r>",
        "ATRV" to "14.1V\r\r>",
        "0101" to "410182076500\r\r>",
        "03" to "430203010420\r\r>",
        "07" to "NO DATA\r\r>",
        "04" to "44\r\r>",
    )

    @Test
    fun `initialize then read the engine`() {
        val obd = client(car)
        assertTrue(obd.initialize())
        assertEquals(listOf("ATZ", "ATE0", "ATL0", "ATS0", "ATH0", "ATSP0", "0100"), sent)
        assertEquals(EngineReadings(coolantC = 83, rpm = 850, speedKmh = 0, voltage = 14.1), obd.readings())
        assertEquals(MonitorStatus(milOn = true, codeCount = 2), obd.status())
        assertEquals(listOf("P0301", "P0420"), obd.storedCodes())
        assertEquals(emptyList<String>(), obd.pendingCodes())
        assertTrue(obd.clearCodes())
    }

    @Test
    fun `car off or not responding`() {
        val obd = client(mapOf("0100" to "SEARCHING...\rUNABLE TO CONNECT\r\r>"))
        assertFalse(obd.initialize())
        assertEquals(EngineReadings(null, null, null, null), obd.readings())
        assertNull(obd.status())
        assertNull(obd.storedCodes())
        assertFalse(obd.clearCodes())
    }
}
