package com.fasosoft.vera.core.sync

import java.io.ByteArrayOutputStream
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** HKDF avec HMAC-SHA256 (RFC 5869) : clés de séance dérivées du secret du QR code. */
object Hkdf {
    private const val HASH_BYTES = 32
    private const val MAX_BLOCKS = 255
    private const val ALGORITHM = "HmacSHA256"

    fun derive(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        require(length in 1..MAX_BLOCKS * HASH_BYTES) { "Longueur refusée" }
        val prk = hmac(if (salt.isEmpty()) ByteArray(HASH_BYTES) else salt, ikm)
        val output = ByteArrayOutputStream()
        var previous = ByteArray(0)
        var counter = 1
        while (output.size() < length) {
            previous = hmac(prk, previous + info + byteArrayOf(counter.toByte()))
            output.write(previous)
            counter++
        }
        return output.toByteArray().copyOf(length)
    }

    private fun hmac(key: ByteArray, data: ByteArray): ByteArray = Mac.getInstance(ALGORITHM).run {
        init(SecretKeySpec(key, ALGORITHM))
        doFinal(data)
    }
}
