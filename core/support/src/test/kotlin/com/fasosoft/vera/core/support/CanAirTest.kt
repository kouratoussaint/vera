package com.fasosoft.vera.core.support

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.48 : clim lue sur le boîtier CAN (lecture seule) et relevé. */
class CanAirTest {
    @Test
    fun `nothing known, no state`() {
        assertNull(CanAir.read(mapOf(0 to 1, CanAir.CANBUS_ID to 294)))
    }

    @Test
    fun `temperatures in half degrees, tenths, low and high`() {
        assertEquals(AirTemp.Degrees(22.0), CanAir.temperature(44))
        assertEquals(AirTemp.Degrees(22.5), CanAir.temperature(225))
        assertEquals(AirTemp.Low, CanAir.temperature(-2))
        assertEquals(AirTemp.High, CanAir.temperature(-3))
        assertNull(CanAir.temperature(-1))
        assertNull(CanAir.temperature(1000))
    }

    @Test
    fun `state read and said`() {
        val state = CanAir.read(
            mapOf(CanAir.POWER to 1, CanAir.AC to 1, CanAir.FAN to 3, CanAir.TEMP_LEFT to 44, CanAir.RECYCLE to 1),
        )!!
        assertEquals("Clim allumée, ventilation 3, 22 degrés, air recyclé.", CanAir.sentence(state))
        assertEquals("La clim est éteinte.", CanAir.sentence(AirState(on = false, fan = 2)))
        assertEquals(
            "Ventilation sans clim, ventilation 2, 21,5 degrés.",
            CanAir.sentence(AirState(ac = false, fan = 2, temperature = AirTemp.Degrees(21.5))),
        )
        assertEquals("Ventilation, chaud au maximum.", CanAir.sentence(AirState(temperature = AirTemp.High)))
    }

    @Test
    fun `log keeps the last changes and writes a report`() {
        var changes = emptyList<CanChange>()
        repeat(CanLog.KEPT + 5) { changes = CanLog.add(changes, CanChange(it.toLong(), CanAir.FAN, it, it + 1)) }
        assertEquals(CanLog.KEPT, changes.size)
        assertEquals("12:00:01  code 21 : 2 → 3", CanLog.line(CanChange(0, 21, 2, 3), "12:00:01"))
        val text = CanLog.markdown(294, mapOf(21 to 3, 10 to 1), listOf("12:00:01  code 21 : 2 → 3"), "Vera 0.48.0")
        assertTrue(text.startsWith("# Relevé du boîtier CAN"))
        assertTrue(text.contains("Type de boîtier (code 1000) : 294"))
        assertTrue(text.contains("code 10 = 1\ncode 21 = 3"))
        assertTrue(text.contains("Ventilation, ventilation 3."))
    }
}
