package com.fasosoft.vera.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.support.DiagnosticLog
import java.io.Closeable

/**
 * v0.74 : tant que Vera relève un boîtier OBD en Wi-Fi.
 * - Le Wi-Fi est tenu éveillé (verrou « haute performance ») : en veille, il rate plus facilement les
 *   balises du petit point d'accès du boîtier quand le Bluetooth (Vera Mobile) occupe la radio.
 * - [active] dit à la liaison du téléphone d'envoyer par tranches espacées (`PacedOutput`).
 * - Le journal note chaque perte et retour du Wi-Fi et chaque liaison radio Bluetooth, à la seconde,
 *   sans nom ni adresse d'appareil, pour voir qui fait tomber l'autre.
 * Rien n'est changé dans les réglages du Wi-Fi ni du Bluetooth.
 */
object WifiKeeper {
    @Volatile
    var active = false
        private set

    /** Prend le verrou et la veille du journal ; à fermer quand la liaison OBD s'arrête. */
    fun hold(context: Context): Closeable {
        val app = context.applicationContext
        val lock = wifiLock(app)
        val network = NetworkLog(app)
        val bluetooth = BluetoothLog()
        runCatching { app.registerReceiver(bluetooth, BluetoothLog.FILTER) }
        active = true
        DiagnosticLog.info(
            Area.OBD,
            "Wi-Fi tenu éveillé pour le boîtier OBD (${if (lock != null) "verrou pris" else "sans verrou"})",
        )
        return Closeable {
            active = false
            runCatching { lock?.release() }
            network.close()
            runCatching { app.unregisterReceiver(bluetooth) }
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("WakelockTimeout")
    private fun wifiLock(context: Context): WifiManager.WifiLock? = runCatching {
        context.getSystemService(WifiManager::class.java)
            ?.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "vera:obd-wifi")
            ?.apply {
                setReferenceCounted(false)
                acquire()
            }
    }.getOrNull()

    /** Perte et retour du réseau Wi-Fi (celui du boîtier), sans son nom. */
    private class NetworkLog(context: Context) :
        ConnectivityManager.NetworkCallback(),
        Closeable {
        private val manager = context.getSystemService(ConnectivityManager::class.java)

        init {
            val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
            runCatching { manager?.registerNetworkCallback(request, this) }
        }

        override fun onAvailable(network: Network) = DiagnosticLog.info(Area.OBD, "Wi-Fi : relié")

        override fun onLost(network: Network) = DiagnosticLog.warn(Area.OBD, "Wi-Fi : perdu")

        override fun close() {
            runCatching { manager?.unregisterNetworkCallback(this) }
        }
    }

    /** Liaisons radio Bluetooth d'Android (Vera Mobile, boîtier Bluetooth…), sans nom ni adresse. */
    private class BluetoothLog : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED ->
                    DiagnosticLog.info(Area.OBD, "Bluetooth : liaison radio ouverte")
                BluetoothDevice.ACTION_ACL_DISCONNECTED ->
                    DiagnosticLog.info(Area.OBD, "Bluetooth : liaison radio fermée")
            }
        }

        companion object {
            val FILTER = IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            }
        }
    }
}
