package com.fasosoft.vera.phone

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothServerSocket
import com.fasosoft.vera.core.sync.SyncProtocol
import java.util.UUID

/**
 * Le canal RFCOMM de Vera (ADR 0041, 0042). v0.69, protocole 2 : un seul UUID gardé, le canal
 * « ouvert » sans appairage Android ; la sécurité vient du secret du QR code, du chiffrement et du
 * code à 6 chiffres confirmé par le conducteur. Le canal « appairé » du lot M0 n'est plus écouté.
 */
enum class PhoneChannel(val label: String, private val uuid: String) {
    OPEN("ouvert", SyncProtocol.UUID_OPEN),
    ;

    @SuppressLint("MissingPermission")
    fun listen(adapter: BluetoothAdapter): BluetoothServerSocket =
        adapter.listenUsingInsecureRfcommWithServiceRecord(SyncProtocol.SERVICE_NAME, UUID.fromString(uuid))
}
