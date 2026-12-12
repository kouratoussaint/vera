package com.fasosoft.vera.phone

import android.bluetooth.BluetoothSocket
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/** v0.69 : liaisons ouvertes, par association ; « Retirer » coupe aussitôt celle du téléphone retiré. */
internal object PhoneLinks {
    private val open = ConcurrentHashMap<String, BluetoothSocket>()

    fun opened(pairId: String, socket: BluetoothSocket) {
        open[pairId] = socket
    }

    fun closed(pairId: String, socket: BluetoothSocket) {
        open.remove(pairId, socket)
    }

    fun drop(pairId: String) {
        try {
            open.remove(pairId)?.close()
        } catch (_: IOException) {
            // Déjà coupée
        }
    }
}
