package com.fasosoft.vera.obd

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.feature.obd.WifiAddress
import com.fasosoft.vera.support.DiagnosticLog
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID

/** Boîtier Bluetooth associé à l'appareil. */
data class PairedDevice(val name: String, val address: String)

/** Accès au Bluetooth : autorisation (Android 12 et plus) et boîtiers déjà associés. */
object BluetoothAccess {
    fun granted(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
        PackageManager.PERMISSION_GRANTED

    fun adapter(context: Context): BluetoothAdapter? =
        context.applicationContext.getSystemService(BluetoothManager::class.java)?.adapter

    // Appelé seulement après granted()
    @SuppressLint("MissingPermission")
    fun pairedDevices(context: Context): List<PairedDevice> {
        if (!granted(context)) return emptyList()
        return adapter(context)?.bondedDevices.orEmpty()
            .map { PairedDevice(it.name ?: it.address, it.address) }
            .sortedBy { it.name.lowercase() }
    }
}

/**
 * Liaison avec un boîtier ELM327, en Bluetooth (profil SPP) ou en Wi-Fi (TCP sur le réseau du
 * boîtier). [send] envoie une commande et lit la réponse jusqu'à l'invite `>` ; à appeler hors du
 * fil principal.
 */
class ElmLink private constructor(
    private val input: InputStream,
    private val output: OutputStream,
    private val socket: Closeable,
) : Closeable {
    fun send(command: String): String {
        output.write("$command\r".toByteArray(Charsets.US_ASCII))
        output.flush()
        return readUntilPrompt(if (command in slowCommands) SLOW_TIMEOUT_MS else TIMEOUT_MS)
    }

    override fun close() {
        try {
            socket.close()
        } catch (_: IOException) {
            // Déjà fermée : rien à faire
        }
    }

    private fun readUntilPrompt(timeoutMs: Long): String {
        val text = StringBuilder()
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (input.available() > 0) {
                val c = input.read()
                if (c < 0) throw IOException("Liaison OBD fermée")
                if (c == PROMPT) return text.toString()
                text.append(c.toChar())
            } else {
                Thread.sleep(POLL_MS)
            }
        }
        throw IOException("Le boîtier OBD ne répond pas")
    }

    companion object {
        private val SPP: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        private val slowCommands = setOf("ATZ", "0100", "03", "07", "04")
        private const val PROMPT = '>'.code
        private const val TIMEOUT_MS = 4_000L
        private const val SLOW_TIMEOUT_MS = 15_000L
        private const val POLL_MS = 20L

        private const val WIFI_CONNECT_MS = 2_500

        /**
         * Ouvre la liaison Wi-Fi avec la première adresse qui répond. La connexion passe par le
         * réseau Wi-Fi même s'il n'a pas internet (sinon un téléphone la tenterait en données mobiles).
         */
        /** [log] faux : nouvel essai d'une série déjà notée au journal (v0.82.1). */
        fun connectWifi(context: Context, candidates: List<WifiAddress>, log: Boolean = true): ElmLink {
            val network = wifiNetwork(context)
            candidates.forEach { address ->
                val socket = network?.socketFactory?.createSocket() ?: Socket()
                try {
                    socket.connect(InetSocketAddress(address.host, address.port), WIFI_CONNECT_MS)
                    socket.soTimeout = SLOW_TIMEOUT_MS.toInt()
                    if (log) DiagnosticLog.info(Area.OBD, "Boîtier Wi-Fi trouvé à $address")
                    return ElmLink(socket.getInputStream(), socket.getOutputStream(), socket)
                } catch (_: IOException) {
                    socket.close()
                }
            }
            throw IOException("Aucun boîtier Wi-Fi ne répond (${candidates.joinToString()})")
        }

        @Suppress("DEPRECATION")
        private fun wifiNetwork(context: Context): Network? {
            val manager = context.getSystemService(ConnectivityManager::class.java) ?: return null
            return manager.allNetworks.firstOrNull {
                manager.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            }
        }

        /** Ouvre la liaison Bluetooth ; certains boîtiers bon marché n'acceptent que la liaison non sécurisée. */
        @SuppressLint("MissingPermission")
        fun connectBluetooth(context: Context, address: String): ElmLink {
            val adapter = BluetoothAccess.adapter(context)?.takeIf { BluetoothAccess.granted(context) }
                ?: throw IOException("Bluetooth absent ou non autorisé")
            val device = adapter.getRemoteDevice(address)
            adapter.cancelDiscovery()
            val socket = try {
                device.createRfcommSocketToServiceRecord(SPP).also { it.connect() }
            } catch (secure: IOException) {
                runCatching { device.createInsecureRfcommSocketToServiceRecord(SPP).also { it.connect() } }
                    .getOrElse { throw secure }
            }
            return ElmLink(socket.inputStream, socket.outputStream, socket)
        }
    }
}
