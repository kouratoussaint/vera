package com.fasosoft.vera.mobile

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

/**
 * Autorisation Bluetooth (« Appareils à proximité » ; la position jusqu'à Android 11, pour chercher
 * l'autoradio) demandée juste avant d'en avoir besoin. À créer pendant la construction de l'activité.
 * [denied] est appelé si l'utilisateur refuse.
 */
internal class BluetoothAccess(private val activity: ComponentActivity, private val denied: () -> Unit) {
    private var pending: (() -> Unit)? = null
    private val launcher =
        activity.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            val action = pending
            pending = null
            if (granted()) action?.invoke() else denied()
        }

    fun granted() = missing().isEmpty()

    /** Lance [action] tout de suite si c'est permis, sinon après l'accord de l'utilisateur. */
    fun then(action: () -> Unit) {
        val needed = missing()
        if (needed.isEmpty()) {
            action()
        } else {
            pending = action
            launcher.launch(needed.toTypedArray())
        }
    }

    private fun missing(): List<String> {
        val wanted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        } else {
            listOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        return wanted.filter { ContextCompat.checkSelfPermission(activity, it) != PackageManager.PERMISSION_GRANTED }
    }
}
