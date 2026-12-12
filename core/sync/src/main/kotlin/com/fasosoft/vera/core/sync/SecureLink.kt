package com.fasosoft.vera.core.sync

import java.io.InputStream
import java.io.OutputStream

/**
 * Liaison chiffrée établie : messages envoyés et reçus, octets comptés dans les deux sens.
 * [confirmCode] : le code à 6 chiffres de cette séance (protocole 2), le même des deux côtés.
 * [protocol] : version commune aux deux côtés pour cette séance (3 pour les données).
 */
class SecureLink internal constructor(
    private val input: InputStream,
    private val output: OutputStream,
    private val sealer: ChannelCipher,
    private val opener: ChannelCipher,
    val confirmCode: String = "",
    val protocol: Int = SyncProtocol.VERSION,
) {
    var bytesSent = 0L
        private set
    var bytesReceived = 0L
        private set

    fun send(message: SyncMessage) {
        val frame = sealer.seal(SyncMessage.encode(message))
        Frames.write(output, frame)
        bytesSent += Frames.sizeOf(frame)
    }

    fun receive(): SyncMessage {
        val frame = Frames.read(input)
        bytesReceived += Frames.sizeOf(frame)
        return SyncMessage.decode(opener.open(frame))
    }

    /** Fin polie ; une liaison déjà coupée n'est pas une erreur ici. */
    fun close() {
        runCatching { send(SyncMessage.Bye) }
    }
}
