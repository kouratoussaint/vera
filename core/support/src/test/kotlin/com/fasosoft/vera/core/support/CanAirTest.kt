package com.fasosoft.vera.core.support

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertEquals(AirTemp.Fahrenheit(76.0), CanAir.temperature(760))
    }

    @Test
    fun `state read and said`() {
        val state = CanAir.read(
            mapOf(CanAir.POWER to 1, CanAir.AC to 1, CanAir.FAN to 3, CanAir.TEMP_LEFT to 44, CanAir.RECYCLE to 1),
        )!!
        assertEquals("Clim allumée, ventilation 3, 22 degrés, air recyclé.", CanAir.sentence(state))
        assertEquals("La clim est éteinte.", CanAir.sentence(AirState(on = false, fan = 2)))
        assertEquals(
            "Clim coupée, ventilation 2, 21,5 degrés.",
            CanAir.sentence(AirState(ac = false, fan = 2, temperature = AirTemp.Degrees(21.5))),
        )
        assertEquals("Chaud au maximum.", CanAir.sentence(AirState(temperature = AirTemp.High)))
        assertEquals("La clim ne donne pas encore son état.", CanAir.sentence(AirState()))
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
        assertTrue(text.contains("Ventilation 3."))
    }

    /** v0.52 : valeurs du relevé de la Corolla du porteur (11 déc. 2026, boîtier 2490480). */
    private fun corolla(vararg changed: Pair<Int, Int>) = mapOf(
        10 to 1, 11 to 1, 12 to 0, 13 to 0, 15 to 0, 16 to 0, 18 to 0, 19 to 1, 20 to 0, 21 to 2, 27 to 780, 65 to 0,
    ) + changed

    @Test
    fun `corolla air outlets and defrosts`() {
        assertEquals(
            "Clim allumée, ventilation 2, 26 degrés, air vers le visage.",
            CanAir.sentence(CanAir.read(corolla())!!),
        )
        assertEquals(
            "Clim allumée, ventilation 2, 24 degrés, air vers le visage et les pieds.",
            CanAir.sentence(CanAir.read(corolla(20 to 1, 27 to 760))!!),
        )
        assertEquals(
            "Clim coupée, ventilation 4, 18 degrés, air vers les pieds et le pare-brise.",
            CanAir.sentence(CanAir.read(corolla(11 to 0, 21 to 4, 18 to 1, 19 to 0, 20 to 1, 27 to 645))!!),
        )
        assertEquals(
            "Clim allumée, ventilation 2, 26 degrés, désembuage du pare-brise, " +
                "dégivrage de la lunette arrière.",
            CanAir.sentence(CanAir.read(corolla(19 to 0, 65 to 1, 16 to 1))!!),
        )
        assertEquals("La clim est éteinte.", CanAir.sentence(CanAir.read(corolla(10 to 0))!!))
    }

    @Test
    fun `counters of the box are recognised, knobs are not`() {
        var counter = CanCounterStats()
        var step = 0
        repeat(4 * 5) {
            val next = (step + 1) % 5
            counter = CanCounters.next(counter, CanChange(0, 105, step, next))
            step = next
        }
        assertTrue(counter.isCounter)
        var fan = CanCounterStats()
        listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 4 to 3, 3 to 2, 2 to 1, 1 to 0, 0 to 1, 1 to 2).forEach { (a, b) ->
            fan = CanCounters.next(fan, CanChange(0, 21, a, b))
        }
        assertFalse(fan.isCounter)
        var temperature = CanCounterStats()
        listOf(760 to 770, 770 to 780, 780 to 770, 770 to 760).forEach { (a, b) ->
            temperature = CanCounters.next(temperature, CanChange(0, 27, a, b))
        }
        assertFalse(temperature.isCounter)
        val text = CanLog.markdown(2490480, mapOf(105 to 4, 134 to 14), emptyList(), "Vera", setOf(105, 134))
        assertTrue(text.contains("code 105 = 4 (compteur, ignoré)"))
    }

    @Test
    fun `changes of the air said in a few words`() {
        val before = CanAir.read(corolla())!!
        fun said(vararg changed: Pair<Int, Int>) = AirChanges.describe(before, CanAir.read(corolla(*changed))!!)
        assertNull(said())
        assertEquals("Ventilation 3.", said(21 to 3))
        assertEquals("24 degrés.", said(27 to 760))
        assertEquals("Clim coupée, air vers le visage et les pieds.", said(11 to 0, 20 to 1))
        assertEquals("Désembuage du pare-brise.", said(19 to 0, 65 to 1))
        assertEquals("Dégivrage de la lunette arrière.", said(16 to 1))
        assertEquals("La clim est éteinte.", said(10 to 0))
        assertEquals(
            "Clim allumée, ventilation 2, 26 degrés, air vers le visage.",
            AirChanges.describe(CanAir.read(corolla(10 to 0))!!, before),
        )
        assertEquals(setOf(10, 11, 12, 13, 15, 16, 18, 19, 20, 21, 27, 65), CanAir.AIR_CODES)
    }
}
