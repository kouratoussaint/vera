package com.fasosoft.vera.feature.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DtcParserTest {
    @Test
    fun `decode code letters and digits`() {
        assertEquals("P0133", DtcParser.decode(0x01, 0x33))
        assertEquals("C0300", DtcParser.decode(0x43, 0x00))
        assertEquals("B1234", DtcParser.decode(0x92, 0x34))
        assertEquals("U1016", DtcParser.decode(0xD0, 0x16))
        assertEquals("P2A00", DtcParser.decode(0x2A, 0x00))
    }

    @Test
    fun `legacy protocols, three codes per line`() {
        val raw = "43 01 33 03 01 00 00\r43 04 20 00 00 00 00\r\r>"
        assertEquals(listOf("P0133", "P0301", "P0420"), DtcParser.parse(raw, "43"))
    }

    @Test
    fun `can single frame with count byte`() {
        assertEquals(listOf("P0301", "P0420"), DtcParser.parse("430203010420\r>", "43"))
        assertEquals(emptyList<String>(), DtcParser.parse("4300\r>", "43"))
    }

    @Test
    fun `can multi frame`() {
        val raw = "00A\r0:430401330301\r1:04200217AAAAAA\r\r>"
        assertEquals(listOf("P0133", "P0301", "P0420", "P0217"), DtcParser.parse(raw, "43"))
    }

    @Test
    fun `no data, searching and errors`() {
        assertEquals(emptyList<String>(), DtcParser.parse("SEARCHING...\rNO DATA\r>", "43"))
        assertNull(DtcParser.parse("UNABLE TO CONNECT\r>", "43"))
        assertNull(DtcParser.parse("?\r>", "43"))
        assertEquals(listOf("P0171"), DtcParser.parse("SEARCHING...\r47 01 71 00 00 00 00\r>", "47"))
    }

    @Test
    fun `elm responses`() {
        assertEquals(listOf(0x7B), ElmResponse.payload("41 05 7B\r>", "4105"))
        assertNull(ElmResponse.payload("NO DATA\r>", "4105"))
        assertEquals(12.6, ElmResponse.voltage("12.6V\r>")!!, 0.001)
        assertNull(ElmResponse.voltage("?\r>"))
        assertTrue(ElmResponse.isError("CAN ERROR\r>"))
    }
}
