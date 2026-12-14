package com.fasosoft.vera.mobile

import com.fasosoft.vera.feature.obd.EngineReadings
import com.fasosoft.vera.mobile.scanner.Elm
import com.fasosoft.vera.mobile.scanner.PidCatalog
import com.fasosoft.vera.mobile.scanner.PidGroup
import com.fasosoft.vera.mobile.scanner.RecordingCsv
import com.fasosoft.vera.mobile.scanner.ScannerWords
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
        var cursor = readExtras(tap, readable, setOf(0x44), 0, rotate = true)
        assertTrue("0144" in car.sent)
        assertEquals(setOf(0x05, 0x0C, 0x06, 0x0E, 0x11, 0x3C, 0x44), tap.values.keys)
        tap.cycle()
        car.sent.clear()
        cursor = readExtras(tap, readable, setOf(0x44), cursor, rotate = true)
        assertTrue("0144" in car.sent)
        assertTrue("01A6" in car.sent)
        assertEquals(148_320.0, tap.values[0xA6]!!, 0.1)
    }

    /** 0.10.1, d'après l'enregistrement du 13 déc. sur la Corolla (6 à 11 % de réponses perdues). */
    @Test
    fun `reponse perdue redemandee une fois, seulement si la voiture fournit la valeur`() {
        val sent = mutableListOf<String>()
        val flaky = object : Elm {
            override fun send(command: String): String {
                sent += command
                return if (sent.count { it == command } == 1) "NO DATA\r>" else "410C0D48\r>"
            }

            override fun close() = Unit
        }
        val tap = ValueTap(flaky)
        tap.supported = setOf(0x0C)
        tap.send("010C")
        assertEquals(listOf("010C", "010C"), sent)
        assertEquals(850.0, tap.values[0x0C]!!, 0.001)
        sent.clear()
        tap.send("0105")
        assertEquals(listOf("0105"), sent)
    }

    @Test
    fun `une seule reponse attendue si le boitier le comprend`() {
        val sent = mutableListOf<String>()
        val elm = object : Elm {
            override fun send(command: String): String {
                sent += command
                return when (command) {
                    "01001" -> "4100BE3EB811\r>"
                    "010C1" -> "410C0D48\r>"
                    else -> "?\r>"
                }
            }

            override fun close() = Unit
        }
        val tap = ValueTap(elm)
        tap.probe()
        tap.send("010C")
        assertEquals("010C1", sent.last())
        assertEquals(850.0, tap.values[0x0C]!!, 0.001)
        // Un boîtier qui ne le comprend pas répond « ? » : les demandes restent normales
        val plain = ValueTap(Car())
        plain.probe()
        plain.send("0105")
        assertEquals(83.0, plain.values[0x05]!!, 0.001)
    }

    @Test
    fun `liste fermee - seulement les valeurs a enregistrer en plus`() {
        val car = Car()
        val tap = ValueTap(car)
        val readable = PidCatalog.readable(setOf(0x06, 0x0E, 0x11, 0x44))
        val cursor = readExtras(tap, readable, setOf(0x44), 0, rotate = false)
        assertEquals(listOf("0144"), car.sent)
        assertEquals(0, cursor)
    }

    @Test
    fun `l'ecran garde une valeur perdue une fois`() {
        val before =
            EngineReadings(coolantC = 92, rpm = 0, speedKmh = 0, voltage = 12.5, loadPercent = 0, fuelRateLh = 0.09)
        val lost =
            EngineReadings(
                coolantC = 92,
                rpm = null,
                speedKmh = 0,
                voltage = 12.5,
                loadPercent = null,
                fuelRateLh = 0.09,
            )
        val shown = ScannerWords.hold(before, lost)
        assertEquals(0, shown.rpm)
        assertEquals(0, shown.loadPercent)
        // Perdue deux fois de suite (le relevé d'avant n'avait rien non plus) : elle s'efface
        assertNull(ScannerWords.hold(lost, lost).rpm)
    }

    @Test
    fun `colonnes en plus dans le CSV`() {
        val extras = listOfNotNull(PidCatalog.of(0x11), PidCatalog.of(0x44))
        assertTrue(RecordingCsv.header(extras = extras).endsWith(";air_exterieur_c;papillon_pct;richesse_commandee"))
        val r = EngineReadings(coolantC = 83, rpm = 850, speedKmh = 0, voltage = 14.1)
        val line = RecordingCsv.line(
            0L,
            r,
            extras = listOf(extras[0] to 50.2, extras[1] to null),
            zone = ZoneId.of("UTC"),
        )
        assertEquals("1970-01-01 00:00:00;0;850;83;14,1;;;;;;;50;", line)
    }
}
