package com.fasosoft.vera.phone

import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.View
import androidx.activity.ComponentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.databinding.ActivityPhonesBinding
import com.fasosoft.vera.support.DiagnosticLog

/**
 * v0.73 : bandeau « Bluetooth coupé » de l'écran Téléphones associés, avec « Activer le Bluetooth ».
 * Il suit l'état du Bluetooth tant que l'écran est visible.
 */
internal class PhonesBluetoothBar(
    private val activity: ComponentActivity,
    private val binding: ActivityPhonesBinding,
) : DefaultLifecycleObserver {
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = render()
    }

    init {
        binding.bluetoothEnable.setOnClickListener {
            DiagnosticLog.info(Area.TELEPHONE, "Téléphone : Bluetooth allumé depuis l'écran des téléphones")
            PhoneBluetooth.enable(activity)
        }
        activity.lifecycle.addObserver(this)
    }

    override fun onStart(owner: LifecycleOwner) {
        activity.registerReceiver(receiver, IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED))
        render()
    }

    override fun onStop(owner: LifecycleOwner) {
        runCatching { activity.unregisterReceiver(receiver) }
    }

    private fun render() {
        val off = PhoneBluetooth.adapter(activity)?.isEnabled != true
        binding.bluetoothOff.visibility = if (off) View.VISIBLE else View.GONE
        binding.add.visibility = if (off) View.GONE else View.VISIBLE
    }
}
