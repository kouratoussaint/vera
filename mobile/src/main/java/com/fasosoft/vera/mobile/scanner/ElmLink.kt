package com.fasosoft.vera.mobile.scanner

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.SystemClock
import com.fasosoft.vera.feature.obd.WifiAddress
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID

/** Un boîtier ELM327 relié : une commande envoyée, sa réponse jusqu'à l'invite `>`. */
internal interface Elm : Closeable {
    fun send(command: String): String
}

/**
 * Liaison directe du téléphone avec un boîtier ELM327 (Vera Mobile 0.9), comme celle de Vera :
 * Bluetooth (profil SPP) ou Wi-Fi (TCP sur le réseau du boîtier, adresses locales seulement). À
 * utiliser hors du fil principal.
 */
internal class ElmLink(
    private val input: InputStream,
    private val output: OutputStream,
    private val socket: Closeable,
) : Elm {
    override fun send(command: String): String {
        output.write("$command\r".toByteArray(Charsets.US_ASCII))
        output.flush()
        return readUntilPrompt(if (command in slowCommands) SLOW_TIMEOUT_MS else TIMEOUT_MS)
    }

    override fun close() {
        try {
            socket.close()
        } catch (_: IOException) {
            // Déjà fermée
        }
    }

    private fun readUntilPrompt(timeoutMs: Long): String {
        val text = StringBuilder()
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (input.available() > 0) {
                val c = input.read()
                if (c < 0) throw IOException("Liaison avec le boîtier fermée")
                if (c == PROMPT) return text.toString()
                text.append(c.toChar())
            } else {
                Thread.sleep(POLL_MS)
            }
        }
        throw IOException("Le boîtier ne répond pas")
    }

    companion object {
        private val SPP: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        private val slowCommands = setOf("ATZ", "0100", "03", "07")
        private const val PROMPT = '>'.code
        private const val TIMEOUT_MS = 4_000L
        private const val SLOW_TIMEOUT_MS = 15_000L
        private const val POLL_MS = 20L
        private const val WIFI_CONNECT_MS = 4_000

        /**
         * Wi-Fi : la connexion passe par le réseau Wi-Fi du boîtier, même sans internet (sinon le
         * téléphone la tenterait en données mobiles). Jamais d'adresse hors du réseau local.
         */
        fun wifi(context: Context, address: WifiAddress): Elm {
            val network = wifiNetwork(context)?.takeIf { WifiAddress.isPrivateIpv4(address.host) }
                ?: throw if (WifiAddress.isPrivateIpv4(
                        address.host,
                    )
                ) {
                    NoWifiException()
                } else {
                    IOException("Adresse hors du réseau local")
                }
            val socket = network.socketFactory.createSocket() ?: Socket()
            try {
                socket.connect(InetSocketAddress(address.host, address.port), WIFI_CONNECT_MS)
                socket.soTimeout = SLOW_TIMEOUT_MS.toInt()
            } catch (error: IOException) {
                socket.close()
                throw error
            }
            return ElmLink(socket.getInputStream(), socket.getOutputStream(), socket)
        }

        @Suppress("DEPRECATION")
        private fun wifiNetwork(context: Context): Network? {
            val manager = context.getSystemService(ConnectivityManager::class.java) ?: return null
            return manager.allNetworks.firstOrNull {
                manager.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            }
        }

        /** Bluetooth : certains boîtiers bon marché n'acceptent que la liaison non sécurisée. */
        @SuppressLint("MissingPermission")
        fun bluetooth(context: Context, address: String): Elm {
            val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
                ?: throw IOException("Pas de Bluetooth")
            val device = adapter.getRemoteDevice(address)
            runCatching { adapter.cancelDiscovery() }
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

/** Le téléphone n'est relié à aucun Wi-Fi : il faut d'abord rejoindre celui du boîtier. */
internal class NoWifiException : IOException("Pas de réseau Wi-Fi")
