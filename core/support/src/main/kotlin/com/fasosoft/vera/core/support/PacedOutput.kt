package com.fasosoft.vera.core.support

import java.io.OutputStream

/**
 * v0.74 : envoi espacé. Sur l'autoradio, le Wi-Fi du boîtier OBD et le Bluetooth de Vera Mobile
 * partagent la même puce et la même antenne : un gros envoi Bluetooth d'un seul tenant peut décrocher
 * le Wi-Fi. Quand [paced] est vrai, l'envoi part par tranches de [SLICE] octets suivies d'une pause de
 * [PAUSE_MS], pour laisser du temps radio au Wi-Fi. Les petits messages (ping, accusés) ne sont pas
 * retardés : la pause ne vient qu'après chaque tranche pleine. Sans Android.
 */
class PacedOutput(
    private val out: OutputStream,
    private val paced: () -> Boolean,
    private val pause: (Long) -> Unit = { Thread.sleep(it) },
) : OutputStream() {
    /** Octets envoyés depuis l'ouverture. */
    var written = 0L
        private set

    /** Vrai si une partie de l'envoi a été espacée. */
    var wasPaced = false
        private set

    private var sinceRest = 0

    override fun write(b: Int) {
        out.write(b)
        written++
        if (paced()) rested(1)
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        if (!paced()) {
            out.write(b, off, len)
            written += len
            return
        }
        var position = off
        val end = off + len
        while (position < end) {
            val size = minOf(SLICE - sinceRest, end - position)
            out.write(b, position, size)
            written += size
            position += size
            rested(size)
        }
    }

    private fun rested(size: Int) {
        wasPaced = true
        sinceRest += size
        if (sinceRest >= SLICE) {
            out.flush()
            pause(PAUSE_MS)
            sinceRest = 0
        }
    }

    override fun flush() = out.flush()

    override fun close() = out.close()

    companion object {
        /** Taille d'une tranche, en octets. */
        const val SLICE = 2_048

        /** Pause après chaque tranche, en millisecondes : au plus ~130 Kio/s, avec des trous pour le Wi-Fi. */
        const val PAUSE_MS = 15L
    }
}
