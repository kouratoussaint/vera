package com.fasosoft.vera.phone

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothServerSocket
import com.fasosoft.vera.core.sync.SyncProtocol
import java.util.UUID

/**
 * Les deux canaux RFCOMM de Vera (ADR 0041) : « ouvert », sans appairage Android, que le
 * téléphone essaie d'abord ; « appairé », en repli. Les messages sont chiffrés dans les deux cas.
 */
enum class PhoneChannel(val label: String, private val uuid: String, private val secure: Boolean) {
    OPEN("ouvert", SyncProtocol.UUID_OPEN, false),
    PAIRED("appairé", SyncProtocol.UUID_PAIRED, true),
    ;

    @SuppressLint("MissingPermission")
    fun listen(adapter: BluetoothAdapter): BluetoothServerSocket {
        val id = UUID.fromString(uuid)
        return if (secure) {
            adapter.listenUsingRfcommWithServiceRecord(SyncProtocol.SERVICE_NAME, id)
        } else {
            adapter.listenUsingInsecureRfcommWithServiceRecord(SyncProtocol.SERVICE_NAME, id)
        }
    }
}
