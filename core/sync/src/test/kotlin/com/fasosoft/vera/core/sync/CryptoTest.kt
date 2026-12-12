package com.fasosoft.vera.core.sync

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CryptoTest {
    private fun hex(text: String) = text.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    @Test
    fun `HKDF donne le vecteur 1 de la RFC 5869`() {
        val okm = Hkdf.derive(
            hex("0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b"),
            hex("000102030405060708090a0b0c"),
            hex("f0f1f2f3f4f5f6f7f8f9"),
            42,
        )
        assertArrayEquals(
            hex("3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf34007208d5b887185865"),
            okm,
        )
    }

    @Test
    fun `HKDF sans sel et sur plusieurs blocs`() {
        assertEquals(100, Hkdf.derive(ByteArray(32) { 1 }, ByteArray(0), ByteArray(0), 100).size)
        assertThrows(IllegalArgumentException::class.java) { Hkdf.derive(ByteArray(1), ByteArray(0), ByteArray(0), 0) }
    }

    @Test
    fun `une trame scellee se rouvre une seule fois`() {
        val key = ByteArray(32) { it.toByte() }
        val sender = ChannelCipher(key, ChannelCipher.PHONE_TO_VERA)
        val receiver = ChannelCipher(key, ChannelCipher.PHONE_TO_VERA)
        val first = sender.seal("bonjour".toByteArray())
        val second = sender.seal("Vera".toByteArray())
        assertEquals("bonjour", receiver.open(first).decodeToString())
        assertEquals("Vera", receiver.open(second).decodeToString())
        assertEquals(SyncFailure.REPLAY, assertThrows(SyncException::class.java) { receiver.open(first) }.reason)
    }

    @Test
    fun `une trame modifiee ou d'une autre cle est refusee`() {
        val sender = ChannelCipher(ByteArray(32) { 7 }, ChannelCipher.VERA_TO_PHONE)
        val frame = sender.seal("réglage".toByteArray())
        val tampered = frame.copyOf().also { it[it.size - 1] = (it[it.size - 1] + 1).toByte() }
        val receiver = ChannelCipher(ByteArray(32) { 7 }, ChannelCipher.VERA_TO_PHONE)
        assertEquals(SyncFailure.BAD_KEY, assertThrows(SyncException::class.java) { receiver.open(tampered) }.reason)
        val other = ChannelCipher(ByteArray(32) { 8 }, ChannelCipher.VERA_TO_PHONE)
        assertEquals(SyncFailure.BAD_KEY, assertThrows(SyncException::class.java) { other.open(frame) }.reason)
        // Le sens compte aussi : même clé, autre sens, autre nonce
        val wrongWay = ChannelCipher(ByteArray(32) { 7 }, ChannelCipher.PHONE_TO_VERA)
        assertEquals(SyncFailure.BAD_KEY, assertThrows(SyncException::class.java) { wrongWay.open(frame) }.reason)
        assertEquals(
            SyncFailure.PROTOCOL,
            assertThrows(SyncException::class.java) {
                receiver.open(ByteArray(3))
            }.reason,
        )
    }

    @Test
    fun `les cles de seance changent avec les nonces et different par sens`() {
        val secret = ByteArray(32) { 3 }
        val a = SessionKeys.derive(secret, ByteArray(16) { 1 }, ByteArray(16) { 2 }, "0011223344556677")
        val b = SessionKeys.derive(secret, ByteArray(16) { 1 }, ByteArray(16) { 9 }, "0011223344556677")
        val frame = a.phone().first.seal("x".toByteArray())
        assertEquals("x", a.vera().second.open(frame).decodeToString())
        assertThrows(SyncException::class.java) { b.vera().second.open(frame) }
        assertThrows(IllegalArgumentException::class.java) { ChannelCipher(ByteArray(16), 1) }
    }
}
