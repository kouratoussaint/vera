package com.fasosoft.vera.device

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.wifi.WifiManager
import android.provider.Settings
import com.fasosoft.vera.feature.assistant.DeviceSpeech

/**
 * Écran, Wi-Fi et Bluetooth d'Android à la voix (v0.33). Sur Android 8.1 (l'autoradio), Vera
 * allume et coupe elle-même le Wi-Fi et le Bluetooth ; ailleurs elle ouvre les réglages. La
 * luminosité demande l'autorisation « Modifier les paramètres système », ouverte au besoin.
 */
internal object DeviceSystem {
    private val speech get() = DeviceSpeech.french

    fun perform(context: Context, command: String): String? = when {
        command.startsWith("luminosite") -> brightness(context, command)
        command.startsWith("wifi") -> wifi(context, command == "wifi-on")
        else -> bluetooth(context, command == "bluetooth-on")
    }

    private fun brightness(context: Context, command: String): String {
        if (!Settings.System.canWrite(context)) {
            open(context, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")))
            return speech.say("luminositeAutorisation")
        }
        val resolver = context.contentResolver
        val current = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, LEVELS[2])
        val target = when (command) {
            "luminosite-plus" -> LEVELS.firstOrNull { it > current } ?: LEVELS.last()
            "luminosite-moins" -> LEVELS.lastOrNull { it < current } ?: LEVELS.first()
            "luminosite-max" -> LEVELS.last()
            else -> LEVELS.first()
        }
        Settings.System.putInt(
            resolver,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
        )
        Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, target)
        return speech.say(command)
    }

    @Suppress("DEPRECATION") // setWifiEnabled : permis jusqu'à Android 9, l'autoradio est en 8.1
    private fun wifi(context: Context, on: Boolean): String {
        val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
        val done = runCatching { wifi?.setWifiEnabled(on) == true }.getOrDefault(false)
        if (done) return speech.say(if (on) "wifi-on" else "wifi-off")
        open(context, Intent(Settings.ACTION_WIFI_SETTINGS))
        return speech.say("wifiReglages")
    }

    @SuppressLint("MissingPermission") // BLUETOOTH_ADMIN jusqu'à Android 11, BLUETOOTH_CONNECT après
    @Suppress("DEPRECATION") // enable() / disable() : permis jusqu'à Android 12
    private fun bluetooth(context: Context, on: Boolean): String {
        val adapter = BluetoothAdapter.getDefaultAdapter()
        val done = try {
            adapter != null &&
                (if (on) adapter.isEnabled || adapter.enable() else !adapter.isEnabled || adapter.disable())
        } catch (_: SecurityException) {
            false
        }
        if (done) return speech.say(if (on) "bluetooth-on" else "bluetooth-off")
        open(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        return speech.say("bluetoothReglages")
    }

    private fun open(context: Context, intent: Intent) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            // Réglage absent de l'autoradio : la phrase suffit
        }
    }

    /** Paliers de luminosité (sur 255). */
    @Suppress("MagicNumber")
    private val LEVELS = listOf(20, 60, 110, 170, 255)
}
