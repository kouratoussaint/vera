package com.fasosoft.vera.core.sync

import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Un sens de la liaison, chiffré en AES-256-GCM. Chaque trame porte son compteur (8 octets) ;
 * le nonce est fait du sens et du compteur, donc jamais réutilisé avec la même clé de séance.
 * Une trame rejouée, dans le désordre ou modifiée est refusée.
 */
class ChannelCipher(private val key: ByteArray, private val direction: Int) {
    private var sent = 0L
    private var received = 0L

    init {
        require(key.size == KEY_BYTES) { "Clé de 32 octets attendue" }
    }

    fun seal(plain: ByteArray): ByteArray {
        sent += 1
        val sealed = cipher(Cipher.ENCRYPT_MODE, sent).doFinal(plain)
        return ByteBuffer.allocate(COUNTER_BYTES + sealed.size).putLong(sent).put(sealed).array()
    }

    fun open(frame: ByteArray): ByteArray {
        val counter = counterOf(frame)
        val plain = try {
            cipher(Cipher.DECRYPT_MODE, counter).doFinal(frame, COUNTER_BYTES, frame.size - COUNTER_BYTES)
        } catch (error: GeneralSecurityException) {
            throw SyncException(SyncFailure.BAD_KEY, error)
        }
        received = counter
        return plain
    }

    /** Compteur d'une trame ; refuse une trame trop courte, rejouée ou dans le désordre. */
    private fun counterOf(frame: ByteArray): Long {
        if (frame.size < COUNTER_BYTES + TAG_BITS / Byte.SIZE_BITS) throw SyncException(SyncFailure.PROTOCOL)
        val counter = ByteBuffer.wrap(frame, 0, COUNTER_BYTES).long
        if (counter <= received) throw SyncException(SyncFailure.REPLAY)
        return counter
    }

    private fun cipher(mode: Int, counter: Long): Cipher {
        val nonce = ByteBuffer.allocate(NONCE_BYTES).putInt(direction).putLong(counter).array()
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
            updateAAD(nonce)
        }
    }

    companion object {
        const val PHONE_TO_VERA = 1
        const val VERA_TO_PHONE = 2
        private const val KEY_BYTES = 32
        private const val COUNTER_BYTES = 8
        private const val NONCE_BYTES = 12
        private const val TAG_BITS = 128
    }
}
