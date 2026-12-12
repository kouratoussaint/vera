package com.fasosoft.vera.mobile

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.fasosoft.vera.core.sync.PairingCode
import com.fasosoft.vera.core.sync.SyncProtocol
import java.io.IOException
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Prise ouverte vers l'autoradio, par quel canal, et en combien de temps. */
internal class Connection(val socket: BluetoothSocket, val channel: String, val connectMs: Long)

/** Pourquoi on n'a pas pu joindre l'autoradio, en mots simples. */
internal class ConnectException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * Trouve l'autoradio et ouvre la liaison RFCOMM (ADR 0041) : par l'adresse du QR code, sinon parmi
 * les appareils déjà appairés, sinon en cherchant son nom Bluetooth. Canal « ouvert » (sans
 * appairage Android) d'abord, « appairé » ensuite ; celui qui a marché passe en tête la fois suivante.
 * À appeler hors du fil principal.
 */
@SuppressLint("MissingPermission")
internal class VeraConnector(private val context: Context) {
    private val adapter: BluetoothAdapter? = context.getSystemService(BluetoothManager::class.java)?.adapter

    fun connect(code: PairingCode): Connection {
        val (adapter, device) = device(code)
        val channels = channels().sortedByDescending { it.first == PairingStore.lastChannel(context) }
        var last: IOException? = null
        for ((label, uuid, secure) in channels) {
            val start = SystemClock.elapsedRealtime()
            val socket = if (secure) {
                device.createRfcommSocketToServiceRecord(UUID.fromString(uuid))
            } else {
                device.createInsecureRfcommSocketToServiceRecord(UUID.fromString(uuid))
            }
            try {
                adapter.cancelDiscovery()
                socket.connect()
                PairingStore.channelWorked(context, label)
                return Connection(socket, label, SystemClock.elapsedRealtime() - start)
            } catch (error: IOException) {
                runCatching { socket.close() }
                last = error
            }
        }
        throw ConnectException("liaison Bluetooth refusée", last)
    }

    private fun device(code: PairingCode): Pair<BluetoothAdapter, BluetoothDevice> {
        val adapter = adapter?.takeIf { it.isEnabled } ?: throw ConnectException("Bluetooth coupé")
        val device = find(adapter, code) ?: throw ConnectException("autoradio introuvable")
        return adapter to device
    }

    private fun channels() = listOf(
        Triple("ouvert", SyncProtocol.UUID_OPEN, false),
        Triple("appairé", SyncProtocol.UUID_PAIRED, true),
    )

    private fun find(adapter: BluetoothAdapter, code: PairingCode): BluetoothDevice? {
        val name = code.bluetoothName
        return when {
            code.address != null -> adapter.getRemoteDevice(code.address)
            name == null -> null
            else -> (adapter.bondedDevices.orEmpty().firstOrNull { it.name == name } ?: discover(adapter, name))
                ?.also { PairingStore.found(context, it.address) }
        }
    }

    /** Recherche des appareils visibles, 12 s au plus, jusqu'à trouver le nom de l'autoradio. */
    private fun discover(adapter: BluetoothAdapter, name: String): BluetoothDevice? {
        var found: BluetoothDevice? = null
        val done = CountDownLatch(1)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                val seen = intent.getStringExtra(BluetoothDevice.EXTRA_NAME) ?: device?.name
                if (device != null && seen == name) {
                    found = device
                    done.countDown()
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(BluetoothDevice.ACTION_FOUND),
            ContextCompat.RECEIVER_EXPORTED,
        )
        try {
            adapter.startDiscovery()
            done.await(DISCOVERY_S, TimeUnit.SECONDS)
        } finally {
            adapter.cancelDiscovery()
            context.unregisterReceiver(receiver)
        }
        return found
    }

    private companion object {
        const val DISCOVERY_S = 12L
    }
}
