package com.fasosoft.vera.launcher

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/** Téléphone relié en Bluetooth (mains libres ou musique), pour l'état de l'en-tête du lanceur. */
object PhoneLink {
    fun connected(context: Context): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Manifest.permission.BLUETOOTH_CONNECT
        } else {
            Manifest.permission.BLUETOOTH
        }
        if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) return false
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        return try {
            adapter != null &&
                adapter.isEnabled &&
                listOf(BluetoothProfile.HEADSET, BluetoothProfile.A2DP).any {
                    adapter.getProfileConnectionState(it) == BluetoothAdapter.STATE_CONNECTED
                }
        } catch (_: SecurityException) {
            false
        }
    }
}
