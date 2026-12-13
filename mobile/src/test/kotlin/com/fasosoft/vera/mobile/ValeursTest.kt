package com.fasosoft.vera.mobile

import com.fasosoft.vera.feature.obd.EngineReadings
import com.fasosoft.vera.mobile.scanner.Elm
import com.fasosoft.vera.mobile.scanner.PidCatalog
import com.fasosoft.vera.mobile.scanner.PidGroup
import com.fasosoft.vera.mobile.scanner.RecordingCsv
import com.fasosoft.vera.mobile.scanner.ValueTap
import com.fasosoft.vera.mobile.scanner.readExtras
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Vera Mobile 0.10 : toutes les valeurs normalisées, décodées, lues à tour de rôle et enregistrées. */
class ValeursTest {
    private class Car : Elm {
        val sent = mutableListOf<String>()

        override fun send(command: String): String {
            sent += command
            return answers[command] ?: "NO DATA\r>"
        }

        override fun close() = Unit

        private val answers = mapOf(
            "0105" to "41057B\r>",
            "010C" to "410C0D48\r>",
            "0111" to "411180\r>",
            "010E" to "410E90\r>",
            "0106" to "410685\r>",
            "013C" to "413C0FA0\r>",
            "0144" to "41448000\r>",
            "01A6" to "41A60016A1C0\r>",
        )
    }

    @Test
    fun `la table est complete et sans doublon`() {
        val all = PidCatalog.all
        assertEquals(77, all.size)
        assertEquals(all.size, all.map { it.code }.toSet().size)
        assertEquals(all.size, all.map { it.key }.toSet().size)
        assertTrue(all.all { it.key.matches(Regex("[a-z0-9_]+")) })
        assertEquals(PidGroup.MOTEUR, PidCatalog.of(0x0C)?.group)
        assertNull(PidCatalog.of(0x00))
        // Une ligne illisible est ignorée, pas la table entière
        assertEquals(1, PidCatalog.parse("0C;regime;Régime;tr/min;2;1/4;0;0;moteur\nZZ;x;y;;1;1;0;0;moteur\n").size)
    }

    @Test
    fun `decodage des valeurs`() {
        fun value(code: Int, vararg bytes: Int) = PidCatalog.of(code)!!.decode(bytes.toList())!!
        assertEquals(850.0, value(0x0C, 0x0D, 0x48), 0.001)
        assertEquals(83.0, value(0x05, 0x7B), 0.001)
        assertEquals(50.2, value(0x11, 0x80), 0.1)
        assertEquals(8.0, value(0x0E, 0x90), 0.001)
        assertEquals(3.9, value(0x06, 0x85), 0.1)
        assertEquals(360.0, value(0x3C, 0x0F, 0xA0), 0.001)
        assertEquals(1.0, value(0x44, 0x80, 0x00), 0.001)
        assertEquals(148_320.0, value(0xA6, 0x00, 0x16, 0xA1, 0xC0), 0.1)
        assertNull(PidCatalog.of(0x0C)!!.decode(listOf(0x0D)))
        assertEquals("1234", PidCatalog.of(0x0C)!!.format(1_234.0).filter { it.isDigit() })
        assertEquals("0,998", PidCatalog.of(0x44)!!.plain(0.998))
    }

    @Test
    fun `chaque reponse est decodee au passage, les autres valeurs a tour de role`() {
        val car = Car()
        val tap = ValueTap(car)
        tap.send("0105")
        tap.send("010C")
        assertEquals(mapOf(0x05 to 83.0, 0x0C to 850.0), tap.values)
        val readable = PidCatalog.readable(setOf(0x05, 0x0C, 0x06, 0x0E, 0x11, 0x3C, 0x44, 0xA6))
        // 0x44 à enregistrer : lue à chaque tour ; les 4 autres manquantes, 4 par tour
        var cursor = readExtras(tap, readable, setOf(0x44), 0)
        assertTrue("0144" in car.sent)
        assertEquals(setOf(0x05, 0x0C, 0x06, 0x0E, 0x11, 0x3C, 0x44), tap.values.keys)
        tap.cycle()
        car.sent.clear()
        cursor = readExtras(tap, readable, setOf(0x44), cursor)
        assertTrue("0144" in car.sent)
        assertTrue("01A6" in car.sent)
        assertEquals(148_320.0, tap.values[0xA6]!!, 0.1)
    }

    @Test
    fun `colonnes en plus dans le CSV`() {
        val extras = listOfNotNull(PidCatalog.of(0x11), PidCatalog.of(0x44))
        assertTrue(RecordingCsv.header(extras).endsWith(";air_exterieur_c;papillon_pct;richesse_commandee"))
        val r = EngineReadings(coolantC = 83, rpm = 850, speedKmh = 0, voltage = 14.1)
        val line = RecordingCsv.line(0L, r, listOf(extras[0] to 50.2, extras[1] to null), ZoneId.of("UTC"))
        assertEquals("1970-01-01 00:00:00;0;850;83;14,1;;;;;;;50;", line)
    }
}
