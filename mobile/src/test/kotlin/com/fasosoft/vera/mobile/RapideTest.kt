package com.fasosoft.vera.mobile

import com.fasosoft.vera.feature.obd.EngineReadings
import com.fasosoft.vera.mobile.scanner.Column
import com.fasosoft.vera.mobile.scanner.Elm
import com.fasosoft.vera.mobile.scanner.LiveReader
import com.fasosoft.vera.mobile.scanner.PidCatalog
import com.fasosoft.vera.mobile.scanner.RecordingCsv
import com.fasosoft.vera.mobile.scanner.RecordingRun
import com.fasosoft.vera.mobile.scanner.RunColumns
import com.fasosoft.vera.mobile.scanner.RunEnd
import com.fasosoft.vera.mobile.scanner.ValueTap
import com.fasosoft.vera.mobile.screens.spareMetric
import com.fasosoft.vera.mobile.screens.spares
import java.io.File
import java.io.StringWriter
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Vera Mobile 0.11, d'après le trajet du 14 décembre sur la Corolla. */
class RapideTest {
    /** Les 31 valeurs que la Corolla fournit (capture du 14 décembre, sans le réservoir ni l'air extérieur). */
    private val corolla = setOf(
        0x04, 0x05, 0x0C, 0x0D, 0x0E, 0x42, 0x43, 0x0F, 0x10, 0x11, 0x33, 0x45, 0x47, 0x49, 0x4C,
        0x06, 0x07, 0x44, 0x15, 0x24, 0x2E, 0x34, 0x3C, 0x3E, 0x1F, 0x21, 0x30, 0x31, 0x4D, 0x4E,
    )

    private class Car : Elm {
        val sent = mutableListOf<String>()

        override fun send(command: String): String {
            sent += command
            return mapOf(
                "010D" to "410D32\r>",
                "010C" to "410C0D48\r>",
                "0104" to "410466\r>",
                "0110" to "41100190\r>",
                "0105" to "41057B\r>",
                "010F" to "410F48\r>",
                "0107" to "410785\r>",
                "ATRV" to "13.8V\r>",
            )[command] ?: "NO DATA\r>"
        }

        override fun close() = Unit
    }

    @Test
    fun `rapide a chaque releve, lent une fois sur cinq`() {
        val car = Car()
        val tap = ValueTap(car)
        val reader = LiveReader(tap, corolla)
        reader.slowExtras = setOf(0x07)
        tap.cycle()
        val first = reader.read()
        assertEquals(listOf("010D", "010C", "0104", "0110", "0105", "010F", "0107", "ATRV"), car.sent)
        assertEquals(83, first.coolantC)
        assertEquals(13.8, first.voltage!!, 0.01)
        assertEquals(50, first.speedKmh)
        repeat(4) {
            car.sent.clear()
            tap.cycle()
            val next = reader.read()
            // 4 questions au lieu de 7 : les valeurs lentes restent celles du dernier relevé lent
            assertEquals(listOf("010D", "010C", "0104", "0110"), car.sent)
            assertEquals(83, next.coolantC)
            assertEquals(13.8, next.voltage!!, 0.01)
            assertEquals(40, next.loadPercent)
            assertEquals(1.33, next.fuelRateLh!!, 0.01)
        }
        car.sent.clear()
        tap.cycle()
        reader.read()
        assertTrue("0105" in car.sent && "ATRV" in car.sent)
    }

    @Test
    fun `CSV sans les colonnes que la voiture ne remplit jamais`() {
        val columns = RecordingCsv.columns(corolla)
        assertFalse(Column.FUEL in columns)
        assertFalse(Column.AMBIENT in columns)
        assertTrue(Column.RATE in columns && Column.L100 in columns && Column.BATTERY in columns)
        assertEquals(Column.entries, RecordingCsv.columns(emptySet()))
        val zone = ZoneId.of("UTC")
        val moving = EngineReadings(coolantC = 88, rpm = 2_000, speedKmh = 72, voltage = 14.1, fuelRateLh = 3.6)
        val lines = sequenceOf(RecordingCsv.header(columns)) +
            (0..600).map { RecordingCsv.line(it * 1_000L, moving, columns, zone = zone) }
        assertEquals("1970-01-01 00:00:00;72;2000;88;14,1;;3,60;5,0;", lines.elementAt(1))
        // Le résumé trouve la vitesse et le débit par l'en-tête : 12 km à 5 L/100
        val summary = RecordingCsv.summary(lines, zone)
        assertEquals(12.0, summary.distanceKm, 0.01)
        assertEquals(5.0, summary.l100!!, 0.01)
    }

    @Test
    fun `arret tout seul une minute apres l'arret du moteur`() {
        val run = RecordingRun(File.createTempFile("obd", ".csv"), StringWriter(), 0L, RunColumns())
        val running = EngineReadings(coolantC = 88, rpm = 800, speedKmh = 0, voltage = 13.8)
        val stopped = running.copy(rpm = 0, voltage = 12.5)
        assertEquals(RunEnd.KEEP, run.write(0L, running))
        assertEquals(RunEnd.KEEP, run.write(1_000L, stopped))
        assertEquals(RunEnd.KEEP, run.write(30_000L, stopped))
        assertEquals(RunEnd.KEEP, run.write(40_000L, running.copy(rpm = null)))
        assertEquals(RunEnd.ENGINE_OFF, run.write(61_000L, stopped))
        // Commencé moteur arrêté (essai contact mis) : jamais d'arrêt tout seul
        val parked = RecordingRun(File.createTempFile("obd", ".csv"), StringWriter(), 0L, RunColumns())
        assertEquals(RunEnd.KEEP, parked.write(0L, stopped))
        assertEquals(RunEnd.KEEP, parked.write(120_000L, stopped))
    }

    @Test
    fun `tuiles - le reservoir de la Corolla cede sa place a la correction d'injection`() {
        val spares = spares(corolla)
        assertEquals(8, spares.size)
        assertEquals(listOf(0x07), spares.mapNotNull { it?.code })
        assertEquals(5, spares.indexOfFirst { it != null })
        assertTrue(spares(emptySet()).all { it == null })
        val pid = PidCatalog.of(0x07)!!
        assertEquals("Injection", pid.tile)
        assertEquals("correction longue", spareMetric(pid, 0.0).state)
        val metric = spareMetric(pid, -2.3)
        assertEquals("-2,3", metric.value)
        assertEquals(0.454, metric.fraction, 0.01)
        assertEquals("non lu", spareMetric(pid, null).state)
    }

    @Test
    fun `compteur plein - 255 ou plus`() {
        val warmUps = PidCatalog.of(0x30)!!
        assertTrue(warmUps.saturated(255.0))
        assertFalse(warmUps.saturated(254.0))
        assertTrue(PidCatalog.of(0x31)!!.saturated(65_535.0))
        assertFalse(PidCatalog.of(0x05)!!.saturated(215.0))
        assertNull(PidCatalog.of(0x05)!!.gauge)
    }
}
