package com.fasosoft.vera.feature.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiAddressTest {
    @Test
    fun `only local network addresses are accepted`() {
        assertTrue(WifiAddress.isPrivateIpv4("192.168.0.10"))
        assertTrue(WifiAddress.isPrivateIpv4("10.0.0.1"))
        assertTrue(WifiAddress.isPrivateIpv4("172.20.1.5"))
        assertFalse(WifiAddress.isPrivateIpv4("172.32.0.1"))
        assertFalse(WifiAddress.isPrivateIpv4("8.8.8.8"))
        assertFalse(WifiAddress.isPrivateIpv4("192.169.0.1"))
        assertFalse(WifiAddress.isPrivateIpv4("192.168.0"))
        assertFalse(WifiAddress.isPrivateIpv4("192.168.0.256"))
        assertFalse(WifiAddress.isPrivateIpv4("exemple.com"))
    }

    @Test
    fun `parse what the driver typed`() {
        assertEquals(WifiAddress("192.168.0.10", 35_000), WifiAddress.parse(" 192.168.0.10 ", "35000"))
        assertNull(WifiAddress.parse("192.168.0.10", "0"))
        assertNull(WifiAddress.parse("192.168.0.10", "70000"))
        assertNull(WifiAddress.parse("1.1.1.1", "35000"))
    }

    @Test
    fun `chosen address first, then the common ones without duplicates`() {
        val chosen = WifiAddress("192.168.1.10", 35_000)
        val candidates = WifiAddress.candidates(chosen)
        assertEquals(chosen, candidates.first())
        assertEquals(WifiAddress.common.size, candidates.size)
        assertEquals(WifiAddress.common, WifiAddress.candidates(null))
        assertEquals("192.168.0.10:35000", WifiAddress.common.first().toString())
    }
}
