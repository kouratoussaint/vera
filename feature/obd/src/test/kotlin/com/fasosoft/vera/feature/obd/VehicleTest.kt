package com.fasosoft.vera.feature.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleTest {
    @Test
    fun `vin over can multi frame and legacy protocols`() {
        val can = "014\r0:490201314731\r1:4A433534343452\r2:37323532333637\r\r>"
        assertEquals("1G1JC5444R7252367", VinParser.parse(can))
        val legacy = "49 02 01 00 00 00 31\r49 02 02 47 31 4A 43\r49 02 03 35 34 34 34\r" +
            "49 02 04 52 37 32 35\r49 02 05 32 33 36 37\r\r>"
        assertEquals("1G1JC5444R7252367", VinParser.parse(legacy))
        assertNull(VinParser.parse("NO DATA\r>"))
        assertNull(VinParser.parse("490201414243\r>"))
    }

    @Test
    fun `vin decoded offline`() {
        assertEquals(VinInfo("Chevrolet", "Amérique du Nord", 1994), VinDecoder.decode("1G1JC5444R7252367", 2026))
        assertEquals(VinInfo("Toyota", "Japon", 2002), VinDecoder.decode("JTDBR32E720123456", 2026))
        assertEquals(VinInfo("Peugeot", "France ou Espagne", 2017), VinDecoder.decode("VF3LCYHZPHS123456", 2026))
        assertEquals("Chevrolet", VinDecoder.decode("1G1ZD5ST5LF123456", 2026)?.make)
        assertEquals(2020, VinDecoder.decode("1G1ZD5ST5LF123456", 2026)?.modelYear)
        assertNull(VinDecoder.decode("VF3LCYHZPHS12345", 2026))
        assertNull(VinDecoder.decode("VF3LCYHZPHS12345O", 2026))
        assertEquals(VinInfo(null, "Afrique", 2025), VinDecoder.decode("AXXXXXXXXSX123456", 2026))
    }

    @Test
    fun `protocol and fuel tables`() {
        assertEquals("ISO 15765-4 CAN (11 bits, 500 kbit/s)", ObdTables.protocol("A6"))
        assertEquals("ISO 9141-2", ObdTables.protocol("3"))
        assertNull(ObdTables.protocol(null))
        assertEquals("Diesel", ObdTables.fuel(4))
        assertNull(ObdTables.fuel(99))
    }

    @Test
    fun `sheet survives export and import`() {
        val sheet =
            VehicleSheet(
                "VF3LCYHZPHS123456",
                "Peugeot",
                "France ou Espagne",
                2017,
                "Diesel",
                "ISO 9141-2",
                listOf(4, 5, 12),
                true,
            )
        assertEquals(sheet, VehicleSheet.fromJson(sheet.toJson()))
        assertNull(VehicleSheet.fromJson("pas du json"))
        assertEquals(VehicleSheet(vin = "X"), VehicleSheet.fromJson("""{"vin":"X","inconnu":1}"""))
    }

    private val car = mapOf(
        "0100" to "4100BE3FA813\r>",
        "0120" to "412090158003\r>",
        "0140" to "4140FED08005\r>",
        "0160" to "416000000001\r>",
        "0180" to "418000000001\r>",
        "01A0" to "41A004000000\r>",
        "0902" to "014\r0:490201314731\r1:4A433534343452\r2:37323532333637\r>",
        "ATDPN" to "A6\r>",
        "0151" to "415101\r>",
        "01A6" to "41A60016A1C0\r>",
        "0104" to "410480\r>",
        "0105" to "41057B\r>",
        "010C" to "410C0D48\r>",
        "010D" to "410D3C\r>",
        "ATRV" to "13.9V\r>",
        "015E" to "415E0050\r>",
    )

    @Test
    fun `vehicle read by obd`() {
        val obd = ObdClient { car[it] ?: "NO DATA\r>" }
        val supported = obd.supportedPids()
        assertTrue(
            0x04 in supported && 0x0C in supported && 0x51 in supported && 0x5E in supported && 0xA6 in supported,
        )
        val vehicle = obd.vehicle()
        assertEquals("1G1JC5444R7252367", vehicle.vin)
        assertEquals("A6", vehicle.protocolCode)
        assertEquals(1, vehicle.fuelTypeCode)
        assertEquals(148_320, vehicle.odometerKm)
        val readings = obd.readings(supported)
        assertEquals(50, readings.loadPercent)
        assertEquals(4.0, readings.fuelRateLh!!, 0.001)
        assertEquals(60, readings.speedKmh)
        assertEquals(4.0 / 60 * 100, readings.instantL100!!, 0.001)
    }

    @Test
    fun `fuel rate estimated from air flow`() {
        val obd = ObdClient { (car + ("0110" to "41100190\r>") - "015E")[it] ?: "NO DATA\r>" }
        val readings = obd.readings(setOf(0x05, 0x0C, 0x0D, 0x10))
        assertEquals(litersPerHourFromMaf(4.0), readings.fuelRateLh!!, 0.0001)
        assertEquals(1.32, litersPerHourFromMaf(4.0), 0.01)
    }

    @Test
    fun `battery alerts`() {
        val monitor = BatteryMonitor()
        assertNull(monitor.onReading(14.1, 800, 0))
        assertEquals(12.9, monitor.onReading(12.9, 800, 1_000)!!, 0.0)
        assertNull(monitor.onReading(12.8, 800, 60_000))
        assertEquals(11.8, monitor.onReading(11.8, 0, 1_000 + BatteryMonitor.REMINDER_MS)!!, 0.0)
        assertNull(monitor.onReading(12.4, 0, 10 * BatteryMonitor.REMINDER_MS))
        assertNull(monitor.onReading(null, 0, 20 * BatteryMonitor.REMINDER_MS))
    }
}
