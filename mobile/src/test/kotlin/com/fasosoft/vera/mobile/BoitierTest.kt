package com.fasosoft.vera.mobile

import android.os.Looper
import com.fasosoft.vera.feature.obd.EngineReadings
import com.fasosoft.vera.feature.obd.WifiAddress
import com.fasosoft.vera.mobile.scanner.Elm
import com.fasosoft.vera.mobile.scanner.NoWifiException
import com.fasosoft.vera.mobile.scanner.RecordingCsv
import com.fasosoft.vera.mobile.scanner.RecordingStore
import com.fasosoft.vera.mobile.scanner.Scanner
import com.fasosoft.vera.mobile.scanner.ScannerFailure
import com.fasosoft.vera.mobile.scanner.ScannerState
import com.fasosoft.vera.mobile.scanner.ScannerTarget
import com.fasosoft.vera.mobile.scanner.ScannerWords
import java.io.IOException
import java.time.ZoneId
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Vera Mobile 0.9 : boîtier OBD lu par le téléphone, avec un faux boîtier ELM327. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BoitierTest {
    private val app = RuntimeEnvironment.getApplication()
    private val wifi = ScannerTarget(true, WifiAddress.common.first(), null, null)
    private val opener = Scanner.opener
    private val zone = ZoneId.of("Africa/Ouagadougou")

    /** Un boîtier branché sur une voiture, contact mis (réponses reprises des essais de `feature:obd`). */
    private class FakeElm(var car: Boolean = true) : Elm {
        val sent = mutableListOf<String>()

        override fun send(command: String): String {
            sent += command
            Thread.sleep(2)
            if (!car && command.startsWith("0")) return "SEARCHING...\rUNABLE TO CONNECT\r\r>"
            return answers[command] ?: "NO DATA\r\r>"
        }

        override fun close() = Unit

        private val answers = mapOf(
            "ATZ" to "\r\rELM327 v1.5\r\r>",
            "0100" to "SEARCHING...\r4100BE3EB811\r\r>",
            "0105" to "41057B\r\r>",
            "010C" to "410C0D48\r\r>",
            "010D" to "410D32\r\r>",
            "0110" to "41100190\r\r>",
            "ATRV" to "14.1V\r\r>",
            "0101" to "410182076500\r\r>",
            "010E" to "410E90\r\r>",
            "0111" to "411180\r\r>",
            "03" to "430203010420\r\r>",
            "07" to "NO DATA\r\r>",
        )
    }

    @Before
    fun vide() {
        Scanner.pollMs = 30L
        RecordingStore.dir(app).listFiles()?.forEach { it.delete() }
    }

    @After
    fun range() {
        Scanner.disconnect()
        until { Scanner.status.state == ScannerState.IDLE }
        Scanner.opener = opener
    }

    /** 0.22.1 : la première réponse à « 0100 » perdue (trajet du 16 déc.) ; la liste est redemandée. */
    @Test
    fun `liste des valeurs redemandee si la reponse se perd`() {
        val elm = object : Elm {
            val inner = FakeElm()
            var asked = 0

            // La première « 0100 » sert à reconnaître la voiture ; les deux suivantes se perdent
            override fun send(command: String): String =
                if (command == "0100" && ++asked in 2..3) "NO DATA\r\r>" else inner.send(command)

            override fun close() = Unit
        }
        Scanner.opener = { _, _ -> elm }
        Scanner.connect(app, wifi)
        until { Scanner.status.supported.isNotEmpty() }
        assertTrue(0x0D in Scanner.status.supported)
        assertEquals(4, elm.asked)
    }

    @Test
    fun `lecture en direct, codes et enregistrement`() {
        val elm = FakeElm()
        Scanner.opener = { _, _ -> elm }
        Scanner.connect(app, wifi)
        until { Scanner.status.state == ScannerState.LIVE }
        val r = Scanner.status.readings!!
        assertEquals(83, r.coolantC)
        assertEquals(850, r.rpm)
        assertEquals(50, r.speedKmh)
        assertEquals(14.1, r.voltage!!, 0.01)
        assertTrue(elm.sent.take(6) == listOf("ATZ", "ATE0", "ATL0", "ATS0", "ATH0", "ATSP0"))

        Scanner.readCodes()
        until { Scanner.status.codes != null }
        val codes = Scanner.status.codes!!
        assertEquals(listOf("P0301", "P0420"), codes.stored)
        assertTrue(codes.milOn)

        Scanner.recorded = setOf(0x11, 0x0E)
        Scanner.record(app, true)
        val run = Scanner.recording!!
        until { run.points >= 3 }
        Scanner.record(app, false)
        assertNull(Scanner.recording)
        val saved = RecordingStore.list(app).single()
        assertTrue(saved.summary.points >= 3)
        assertEquals(50, saved.summary.maxSpeedKmh)
        val csv = saved.file.readLines()
        // Colonnes en plus : seulement les valeurs choisies que la voiture fournit (0x11 et 0x0E ici)
        // 0.11 : sans les colonnes que ce faux boîtier ne fournit pas (débit, réservoir, air extérieur)
        val header = "date_heure;vitesse_km_h;regime_tr_min;liquide_refroidissement_c;batterie_v;charge_pct;" +
            "air_admission_c;avance_allumage_deg;papillon_pct"
        assertEquals(header, csv.first())
        assertTrue(csv[1].endsWith(";8,0;50"))
        Scanner.recorded = emptySet()

        Scanner.disconnect()
        until { Scanner.status.state == ScannerState.IDLE }
        assertNull(Scanner.status.failure)
    }

    @Test
    fun `contact coupe - le boitier attend la voiture`() {
        Scanner.opener = { _, _ -> FakeElm(car = false) }
        Scanner.connect(app, wifi)
        until { Scanner.status.state == ScannerState.WAITING_CAR }
        Scanner.record(app, true)
        assertTrue(Scanner.status.connected)
    }

    @Test
    fun `pas de Wi-Fi, boitier muet, aucun boitier choisi`() {
        Scanner.opener = { _, _ -> throw NoWifiException() }
        Scanner.connect(app, wifi)
        until { Scanner.status.state == ScannerState.IDLE && Scanner.status.failure != null }
        assertEquals(ScannerFailure.NO_WIFI, Scanner.status.failure)

        Scanner.opener = { _, _ -> throw IOException("refusé") }
        Scanner.connect(app, wifi)
        until { Scanner.status.state == ScannerState.IDLE && Scanner.status.failure == ScannerFailure.UNREACHABLE }

        Scanner.connect(app, ScannerTarget(false, WifiAddress.common.first(), null, null))
        assertEquals(ScannerFailure.NO_DEVICE, Scanner.status.failure)
    }

    @Test
    fun `fichier CSV et resume`() {
        val start = 1_765_900_000_000L
        val moving = EngineReadings(coolantC = 88, rpm = 2_000, speedKmh = 72, voltage = 14.1, fuelRateLh = 3.6)
        val line = RecordingCsv.line(start, moving, zone = zone)
        assertEquals("2025-12-16 15:46:40;72;2000;88;14,1;;3,60;5,0;;;", line)
        // 10 minutes à 72 km/h (12 km) en consommant 3,6 L/h (0,6 L) : 5 L/100
        val lines =
            sequenceOf(RecordingCsv.HEADER) +
                (0..600).map { RecordingCsv.line(start + it * 1_000L, moving, zone = zone) }
        val summary = RecordingCsv.summary(lines, zone)
        assertEquals(601, summary.points)
        assertEquals(12.0, summary.distanceKm, 0.01)
        assertEquals(5.0, summary.l100!!, 0.01)
        assertEquals(600_000L, summary.durationMs)
        assertEquals("10 min · 12,0 km · 5,0 L/100 · maxi 72 km/h", ScannerWords.summary(summary))
        assertEquals("3 s · maxi 72 km/h · 4 relevés", ScannerWords.summary(RecordingCsv.summary(lines.take(5), zone)))
    }

    @Test
    fun `adresse du boitier Wi-Fi`() {
        assertEquals(WifiAddress("192.168.0.10", 35_000), ScannerWords.address("192.168.0.10:35000"))
        assertEquals(WifiAddress("192.168.0.10", 35_000), ScannerWords.address(" 192.168.0.10 "))
        assertEquals(WifiAddress("10.0.0.2", 23), ScannerWords.address("10.0.0.2:23"))
        assertNull(ScannerWords.address("8.8.8.8:35000"))
        assertNull(ScannerWords.address("boitier.example.com"))
        assertNotNull(ScannerWords.address("172.16.4.1"))
        assertEquals("1 h 05", ScannerWords.duration(3_900_000L))
    }

    /** Laisse tourner le fil du boîtier et le fil principal jusqu'à [done] (5 s au plus). */
    private fun until(done: () -> Boolean) {
        repeat(STEPS) {
            shadowOf(Looper.getMainLooper()).idle()
            if (done()) return
            Thread.sleep(STEP_MS)
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("attente trop longue : ${Scanner.status}", done())
    }

    private companion object {
        const val STEPS = 250
        const val STEP_MS = 20L
    }
}
