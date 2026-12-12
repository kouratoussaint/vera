package com.fasosoft.vera.core.sync

import java.io.DataInputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer

/** Trames de la liaison : longueur sur 4 octets, puis le contenu, en une seule écriture. */
object Frames {
    private const val LENGTH_BYTES = 4

    fun write(output: OutputStream, frame: ByteArray) {
        if (frame.size > SyncProtocol.MAX_FRAME) throw SyncException(SyncFailure.TOO_LARGE)
        output.write(ByteBuffer.allocate(LENGTH_BYTES + frame.size).putInt(frame.size).put(frame).array())
        output.flush()
    }

    fun read(input: InputStream): ByteArray {
        val data = DataInputStream(input)
        return try {
            val size = data.readInt()
            if (size !in 0..SyncProtocol.MAX_FRAME) throw SyncException(SyncFailure.TOO_LARGE)
            ByteArray(size).also(data::readFully)
        } catch (error: EOFException) {
            throw SyncException(SyncFailure.CLOSED, error)
        }
    }

    /** Taille d'une trame sur la liaison, en-tête compris. */
    fun sizeOf(frame: ByteArray) = LENGTH_BYTES + frame.size
}
