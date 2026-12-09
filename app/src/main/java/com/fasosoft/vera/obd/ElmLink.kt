package com.fasosoft.vera.obd

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import java.io.Closeable
import java.io.IOException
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
 * Liaison série Bluetooth (profil SPP) avec un boîtier ELM327. [send] envoie une commande et lit
 * la réponse jusqu'à l'invite `>` ; à appeler hors du fil principal.
 */
class ElmLink private constructor(private val socket: BluetoothSocket) : Closeable {
    private val input = socket.inputStream
    private val output = socket.outputStream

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

        /** Ouvre la liaison ; certains boîtiers bon marché n'acceptent que la liaison non sécurisée. */
        @SuppressLint("MissingPermission")
        fun connect(context: Context, address: String): ElmLink {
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
            return ElmLink(socket)
        }
    }
}
