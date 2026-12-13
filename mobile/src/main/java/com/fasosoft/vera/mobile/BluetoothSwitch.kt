package com.fasosoft.vera.mobile

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

/**
 * Bluetooth du téléphone activé ou désactivé (Vera Mobile 0.8) : [watch] suit ses changements tant
 * que l'écran est visible, [turnOn] ouvre la fenêtre d'Android « Autoriser … à activer le
 * Bluetooth ». Il faut l'autorisation Bluetooth avant [turnOn] (Android 12 et plus).
 * À créer pendant la construction de l'activité.
 */
internal class BluetoothSwitch(private val activity: ComponentActivity) {
    private var answer: ((Boolean) -> Unit)? = null
    private val launcher =
        activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            val done = answer
            answer = null
            done?.invoke(!off(activity))
        }

    /**
     * [action] tout de suite si le Bluetooth est activé, sinon après l'avoir fait activer ;
     * [refused] s'il reste désactivé.
     */
    fun then(action: () -> Unit, refused: () -> Unit) {
        if (!off(activity)) action() else turnOn { on -> if (on) action() else refused() }
    }

    /** [done] reçoit vrai si le Bluetooth est activé à la fermeture de la fenêtre d'Android. */
    fun turnOn(done: (Boolean) -> Unit) {
        answer = done
        try {
            launcher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        } catch (_: ActivityNotFoundException) {
            settings()
        } catch (_: SecurityException) {
            settings()
        }
    }

    /** Pas de fenêtre d'Android : les réglages Bluetooth ; [watch] verra l'allumage. */
    private fun settings() {
        answer = null
        runCatching { activity.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
    }

    /** [changed] reçoit vrai à l'allumage, faux à l'extinction, aussi au retour sur l'écran si ça a changé. */
    fun watch(changed: (on: Boolean) -> Unit) {
        // Connu au premier affichage (l'activité n'a pas encore de contexte à sa construction)
        var known: Boolean? = null
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val on = when (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)) {
                    BluetoothAdapter.STATE_ON -> true
                    BluetoothAdapter.STATE_OFF -> false
                    else -> return
                }
                known = on
                changed(on)
            }
        }
        activity.lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
                    ContextCompat.registerReceiver(activity, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
                    val now = !off(activity)
                    val before = known
                    known = now
                    if (before != null && now != before) changed(now)
                }

                override fun onStop(owner: LifecycleOwner) = activity.unregisterReceiver(receiver)
            },
        )
    }

    companion object {
        /** Le téléphone a le Bluetooth, mais il est désactivé. */
        fun off(context: Context): Boolean {
            val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
            return adapter != null && !adapter.isEnabled
        }
    }
}
