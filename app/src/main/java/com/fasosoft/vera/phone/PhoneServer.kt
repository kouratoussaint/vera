package com.fasosoft.vera.phone

import android.Manifest
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.support.DiagnosticLog
import java.io.IOException

/**
 * Écoute de Vera Mobile (v0.67, ADR 0041 ; un seul canal depuis v0.69) : un fil par canal RFCOMM,
 * démarré par le service de Vera dès qu'un téléphone est associé (ou qu'un QR code est affiché).
 * Si le Bluetooth est coupé, l'écoute reprend d'elle-même quand il revient.
 */
object PhoneServer {
    private val listeners = mutableListOf<Listener>()

    @Synchronized
    fun start(context: Context) {
        if (listeners.isNotEmpty() || !PairedPhones.any(context) || !allowed(context)) return
        val app = context.applicationContext
        PhoneChannel.entries.mapTo(listeners) { Listener(app, it).also(Thread::start) }
        // v0.71 : changements des téléphones appliqués à chaque arrêt
        PhoneChanges.watch(app)
        DiagnosticLog.info(Area.TELEPHONE, "Téléphone : écoute de Vera Mobile démarrée")
    }

    /** Plus aucun téléphone associé : Vera n'écoute plus. */
    @Synchronized
    fun stop() {
        listeners.forEach(Listener::shutdown)
        listeners.clear()
        PhoneLinkState.update { it.copy(listening = false) }
    }

    private fun allowed(context: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
        PackageManager.PERMISSION_GRANTED

    private class Listener(private val context: Context, private val channel: PhoneChannel) :
        Thread("vera-liaison-${channel.name.lowercase()}") {
        @Volatile private var stopped = false

        @Volatile private var server: BluetoothServerSocket? = null
        private var lastProblem: String? = null

        fun shutdown() {
            stopped = true
            runCatching { server?.close() }
            interrupt()
        }

        override fun run() {
            while (!stopped) {
                val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
                val on = adapter != null && adapter.isEnabled
                // v0.73 : Bluetooth coupé une minute avec un téléphone associé → Vera propose de l'allumer
                BluetoothReminder.observe(context, !on)
                if (adapter != null && on) {
                    listen(adapter)
                } else {
                    PhoneLinkState.update { it.copy(listening = false, bluetoothOff = true) }
                }
                if (!stopped) runCatching { sleep(RETRY_MS) }
            }
        }

        private fun listen(adapter: android.bluetooth.BluetoothAdapter) {
            try {
                val socket = channel.listen(adapter).also { server = it }
                PhoneLinkState.update { it.copy(listening = true, bluetoothOff = false) }
                lastProblem = null
                while (!stopped) PhoneSession.start(context, socket.accept(), channel)
            } catch (error: IOException) {
                problem(error)
            } catch (error: SecurityException) {
                problem(error)
            } finally {
                runCatching { server?.close() }
            }
        }

        /** Une seule ligne au journal par problème, pas une toutes les 15 s. */
        private fun problem(error: Exception) {
            val text = error.javaClass.simpleName
            if (!stopped && text != lastProblem) {
                lastProblem = text
                DiagnosticLog.warn(Area.TELEPHONE, "Téléphone : écoute du canal ${channel.label} arrêtée ($text)")
            }
        }

        private companion object {
            const val RETRY_MS = 15_000L
        }
    }
}
