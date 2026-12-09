package com.fasosoft.vera.feature.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EngineWatchTest {
    private fun readings(coolant: Int = 90, volts: Double = 14.0, rpm: Int = 800, rate: Double? = 3.6) =
        EngineReadings(coolant, rpm, 50, volts, 30, rate)

    @Test
    fun `fuel used between two trip summaries`() {
        val watch = EngineWatch()
        watch.onReadings(readings(), 0)
        // 3,6 L/h pendant 10 minutes, relevé toutes les 5 s
        (1..120).forEach { watch.onReadings(readings(), it * 5_000L) }
        assertEquals(0.6, watch.takeLiters()!!, 0.0001)
        assertNull(watch.takeLiters())
        watch.pause()
        watch.onReadings(readings(), 10_000_000)
        watch.onReadings(readings(), 10_005_000)
        assertEquals(0.005, watch.takeLiters()!!, 0.0001)
    }

    @Test
    fun `long gaps are capped and missing rates ignored`() {
        val watch = EngineWatch()
        watch.onReadings(readings(), 0)
        watch.onReadings(readings(), 600_000)
        assertEquals(0.03, watch.takeLiters()!!, 0.0001)
        watch.onReadings(readings(rate = null), 605_000)
        assertNull(watch.takeLiters())
    }

    @Test
    fun `alerts for overheating and battery`() {
        val watch = EngineWatch()
        assertEquals(emptyList<EngineWatch.Alert>(), watch.onReadings(readings(), 0))
        assertEquals(
            listOf(EngineWatch.Alert.Overheating(108), EngineWatch.Alert.Battery(12.8, 800)),
            watch.onReadings(readings(coolant = 108, volts = 12.8), 1_000),
        )
    }

    @Test
    fun `sheet built from the obd reading`() {
        val reading = VehicleReading("VF3LCYHZPHS123456", "A6", 4, setOf(12, 5, 4), 120_000)
        assertEquals(
            VehicleSheet(
                "VF3LCYHZPHS123456",
                "Peugeot",
                "France ou Espagne",
                2017,
                "Diesel",
                "ISO 15765-4 CAN (11 bits, 500 kbit/s)",
                listOf(4, 5, 12),
                true,
            ),
            VehicleSheets.from(reading, 2026),
        )
        assertEquals(VehicleSheet(), VehicleSheets.from(VehicleReading(null, null, null, emptySet(), null), 2026))
    }
}
