package com.fasosoft.vera.mobile

import com.fasosoft.vera.mobile.scanner.Elm
import com.fasosoft.vera.mobile.scanner.LiveReader
import com.fasosoft.vera.mobile.scanner.ToyotaTank
import com.fasosoft.vera.mobile.scanner.ValueTap
import com.fasosoft.vera.mobile.screens.spares
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Dev Vera Mobile, Vera Mobile 0.21 : réservoir lu au tableau de bord des Toyota (planche
 * MobileWidgetReservoir). Sans Android : un faux boîtier répond comme la Corolla.
 */
class ToyotaTest {
    /** Faux boîtier : le tableau de bord répond « 61 29 38 » (28 L) seulement avec l'en-tête 7C0. */
    private class Car(private val tank: Boolean) : Elm {
        val sent = mutableListOf<String>()
        private var header = "7DF"

        override fun send(command: String): String {
            sent += command
            if (command.startsWith("ATSH")) header = command.removePrefix("ATSH")
            return when {
                command == "2129" && header == "7C0" && tank -> "612938\r>"
                command == "2129" -> "NO DATA\r>"
                command.startsWith("AT") -> "OK\r>"
                command == "010D" -> "410D32\r>"
                else -> "NO DATA\r>"
            }
        }

        override fun close() = Unit
    }

    @Test
    fun `reponse du tableau de bord en litres`() {
        assertEquals(28.0, ToyotaTank.liters("612938\r>")!!, 0.001)
        assertEquals(28.0, ToyotaTank.liters("61 29 38")!!, 0.001)
        assertNull(ToyotaTank.liters("NO DATA"))
        assertNull(ToyotaTank.liters("7F2112"))
    }

    @Test
    fun `lecture avec l en-tete 7C0, puis l en-tete habituel remis`() {
        val car = Car(tank = true)
        val tap = ValueTap(car)
        assertEquals(28.0, ToyotaTank.read(tap)!!, 0.001)
        assertEquals(listOf("ATSH7C0", "ATCRA7C8", "2129", "ATCRA", "ATSH7DF"), car.sent)
        assertEquals(28.0, tap.values[ToyotaTank.CODE]!!, 0.001)
        val other = Car(tank = false)
        assertNull(ToyotaTank.read(ValueTap(other)))
        assertEquals("ATSH7DF", other.sent.last())
    }

    @Test
    fun `tuile du reservoir et cadence de lecture`() {
        val corolla = setOf(0x04, 0x05, 0x0C, 0x0D, 0x07, 0x0F)
        assertTrue(spares(corolla + ToyotaTank.CODE).contains(ToyotaTank.PID))
        assertFalse(spares(corolla).contains(ToyotaTank.PID))
        val car = Car(tank = true)
        val reader = LiveReader(ValueTap(car), corolla + ToyotaTank.CODE)
        reader.slowExtras = setOf(ToyotaTank.CODE)
        repeat(READINGS) { reader.read() }
        assertEquals(1, car.sent.count { it == "2129" })
        assertFalse(car.sent.any { it.startsWith("012129") })
    }

    private companion object {
        /** 30 relevés = 6 relevés lents : une lecture du réservoir (la première a eu lieu à la liaison). */
        const val READINGS = 30
    }
}
