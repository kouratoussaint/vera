package com.fasosoft.vera.mobile

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.core.content.ContextCompat
import java.util.concurrent.atomic.AtomicInteger

/**
 * Cohabitation (lot M0) : pendant un essai, surveille la musique (A2DP) et les appels (HFP) du
 * téléphone. Compte les déconnexions de ces profils et les moments où la musique ne jouait plus
 * alors qu'elle jouait au début de l'essai.
 */
@SuppressLint("MissingPermission")
internal class AudioWatch(private val context: Context) {
    private val adapter: BluetoothAdapter? = context.getSystemService(BluetoothManager::class.java)?.adapter
    private val audio = context.getSystemService(AudioManager::class.java)
    private val drops = AtomicInteger()
    private val silences = AtomicInteger()
    private var musicAtStart = false
    private var playingAtStart = false
    private var callsAtStart = false
    private var result: String? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1) == BluetoothProfile.STATE_DISCONNECTED) {
                drops.incrementAndGet()
            }
        }
    }

    fun start() {
        musicAtStart = connected(BluetoothProfile.A2DP)
        callsAtStart = connected(BluetoothProfile.HEADSET)
        playingAtStart = audio?.isMusicActive == true
        val filter = IntentFilter().apply {
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
    }

    /** À chaque tentative : la musique qui jouait au début joue-t-elle encore ? */
    fun sample() {
        if (playingAtStart && audio?.isMusicActive != true) silences.incrementAndGet()
    }

    /** « Musique Bluetooth en lecture, aucune coupure · appels reliés » ; le même texte aux appels suivants. */
    fun stop(): String = result ?: verdict().also {
        result = it
        runCatching { context.unregisterReceiver(receiver) }
    }

    private fun verdict(): String {
        val music = when {
            !musicAtStart -> "musique Bluetooth non reliée"
            !connected(BluetoothProfile.A2DP) -> "musique Bluetooth décrochée"
            playingAtStart -> "musique Bluetooth en lecture"
            else -> "musique Bluetooth reliée"
        }
        val calls = if (callsAtStart && connected(BluetoothProfile.HEADSET)) "appels reliés" else "appels non reliés"
        val cuts = drops.get() + silences.get()
        val verdict = if (cuts == 0) "aucune coupure" else "coupures ×$cuts"
        return "$music, $verdict · $calls"
    }

    private fun connected(profile: Int) = runCatching {
        adapter?.getProfileConnectionState(profile) == BluetoothAdapter.STATE_CONNECTED
    }.getOrDefault(false)
}
