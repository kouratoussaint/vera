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
        val ready = Readiness.Monitor.entries.map { Readiness(it, complete = true) }
            .sortedBy {
                listOf(
                    Readiness.Monitor.CATALYST,
                    Readiness.Monitor.OXYGEN_SENSOR,
                    Readiness.Monitor.MISFIRE,
                    Readiness.Monitor.EVAP,
                ).indexOf(it.monitor)
            }
        assertEquals(MonitorStatus(milOn = true, codeCount = 2, readiness = ready), obd.status())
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

    @Test
    fun `fuel level, outside and intake air only when the car announces them`() {
        val answers = car + mapOf("012F" to "412F9E\r\r>", "0146" to "414647\r\r>", "010F" to "410F51\r\r>")
        val all = client(answers).readings(setOf(0x05, 0x0C, 0x0D, 0x2F, 0x46, 0x0F))
        assertEquals(61, all.fuelLevelPercent)
        assertEquals(31, all.ambientC)
        assertEquals(41, all.intakeC)
        sent.clear()
        val none = client(answers).readings()
        assertEquals(null, none.fuelLevelPercent)
        assertTrue("012F" !in sent && "0146" !in sent && "010F" !in sent)
    }

    @Test
    fun `readiness of a petrol engine, none for a diesel`() {
        // B : raté d'allumage disponible et pas terminé ; C : catalyseur et EVAP ; D : EVAP pas terminé
        assertEquals(
            listOf(
                Readiness(Readiness.Monitor.CATALYST, true),
                Readiness(Readiness.Monitor.MISFIRE, false),
                Readiness(Readiness.Monitor.EVAP, false),
            ),
            readiness(listOf(0x00, 0x11, 0x05, 0x04)),
        )
        assertEquals(emptyList<Readiness>(), readiness(listOf(0x00, 0x08, 0xFF, 0x00)))
        assertEquals(emptyList<Readiness>(), readiness(listOf(0x00)))
    }
}
