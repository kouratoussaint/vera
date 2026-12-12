package com.fasosoft.vera.core.sync

import java.security.SecureRandom
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingCodeTest {
    @Test
    fun `le QR code se relit a l'identique`() {
        val code = PairingCode.create("Vera de Toussaint & Cie", "aa:bb:cc:dd:ee:0f", "CAR-KIT é", SecureRandom())
        val text = code.text()
        assertTrue(text.startsWith("vera://associer?v=2&id="))
        val read = PairingCode.parse(text)!!
        assertEquals(code.pairId, read.pairId)
        assertArrayEquals(code.secret, read.secret)
        assertEquals("Vera de Toussaint & Cie", read.veraName)
        assertEquals("AA:BB:CC:DD:EE:0F", read.address)
        assertEquals("CAR-KIT é", read.bluetoothName)
        assertEquals(32, read.credentials().secret.size)
        assertEquals(16, read.pairId.length)
        assertEquals(code.expiresAt, read.expiresAt)
    }

    @Test
    fun `le QR code ne vaut que deux minutes`() {
        val code = PairingCode.create("Vera", null, null, SecureRandom(), nowSeconds = 1_000)
        assertEquals(1_120L, code.expiresAt)
        assertTrue(code.text().contains("&exp=1120"))
        assertFalse(code.expired(1_000))
        assertFalse(code.expired(1_120))
        assertTrue(code.expired(1_121))
        assertTrue(PairingCode.parse(code.text())!!.expired(2_000))
        // Un code gardé sans fin de validité (téléphone déjà associé) ne périme pas
        assertFalse(PairingCode(code.pairId, code.secret, "Vera", null, null).expired(Long.MAX_VALUE))
    }

    @Test
    fun `l'adresse cachee d'Android n'est pas gardee`() {
        val code = PairingCode.create("Vera", PairingCode.HIDDEN_ADDRESS, null)
        assertNull(code.address)
        val read = PairingCode.parse(code.text())!!
        assertNull(read.address)
        assertNull(read.bluetoothName)
        assertNull(PairingCode.create("Vera", "pas une adresse", null).address)
    }

    @Test
    fun `un autre QR code est ignore`() {
        val good = PairingCode.create("Vera", null, "X").text()
        assertNull(PairingCode.parse("https://exemple.com"))
        assertNull(PairingCode.parse(good.replace("v=2", "v=1")))
        assertNull(PairingCode.parse(good.replace(Regex("&exp=[^&]+"), "")))
        assertNull(PairingCode.parse(good.replace(Regex("s=[^&]+"), "s=AAAA")))
        assertNull(PairingCode.parse(good.replace(Regex("id=[^&]+"), "id=xyz")))
        assertNull(PairingCode.parse(good + "&" + "x".repeat(600)))
        assertEquals("Vera", PairingCode.parse(good.replace(Regex("&nom=[^&]+"), "") + "&bad")!!.veraName)
    }
}
