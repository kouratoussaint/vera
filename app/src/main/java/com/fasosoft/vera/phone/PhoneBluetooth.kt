package com.fasosoft.vera.phone

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.ComponentActivity
import com.fasosoft.vera.R
import com.fasosoft.vera.core.sync.PairingCode
import com.fasosoft.vera.ui.SystemScreens
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ADDED = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)

/** v0.69 : Bluetooth de l'autoradio pour l'association, et textes d'un téléphone associé. */
internal object PhoneBluetooth {
    private const val VISIBLE_S = 120
    private const val MINUTE_MS = 60_000L
    private const val HOUR_MIN = 60L
    private const val DAY_H = 24L

    fun adapter(context: Context): BluetoothAdapter? = context.getSystemService(BluetoothManager::class.java)?.adapter

    /** QR code neuf (2 min), ou rien si le Bluetooth est coupé : l'écran d'Android le propose alors. */
    @SuppressLint("MissingPermission")
    fun code(activity: ComponentActivity): PairingCode? {
        val adapter = adapter(activity)
        if (adapter?.isEnabled != true) {
            SystemScreens.open(activity, Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            return null
        }
        val name = runCatching { adapter.name }.getOrNull()
        return PairingCode.create(activity.getString(R.string.app_name), address(activity, adapter), name)
    }

    /**
     * v0.73 : allume le Bluetooth tout de suite (permis jusqu'à Android 12, comme « allume le
     * Bluetooth ») ; sinon Android demande lui-même l'accord.
     */
    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun enable(activity: ComponentActivity) {
        val adapter = adapter(activity)
        val done = runCatching { adapter?.isEnabled == true || adapter?.enable() == true }.getOrDefault(false)
        if (!done) SystemScreens.open(activity, Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
    }

    /** L'autoradio visible 2 minutes, si le téléphone ne le trouve pas par son adresse. */
    fun discoverable(activity: ComponentActivity) {
        val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
            .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, VISIBLE_S)
        SystemScreens.open(activity, intent)
    }

    /** « Associé le 9 déc. · liaison il y a 2 min ». */
    fun subtitle(context: Context, phone: PairedPhone, now: Long): String {
        val added = Instant.ofEpochMilli(phone.addedAt).atZone(ZoneId.systemDefault()).format(ADDED)
        return context.getString(R.string.phones_row_sub, added, seen(context, phone.lastSeenAt, now))
    }

    private fun seen(context: Context, at: Long, now: Long): String {
        val minutes = (now - at).coerceAtLeast(0) / MINUTE_MS
        return when {
            minutes < 1 -> context.getString(R.string.phones_seen_now)
            minutes < HOUR_MIN -> context.getString(R.string.phones_seen_minutes, minutes.toInt())
            minutes < HOUR_MIN * DAY_H -> context.getString(R.string.phones_seen_hours, (minutes / HOUR_MIN).toInt())
            else -> context.getString(
                R.string.phones_seen_day,
                Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).format(ADDED),
            )
        }
    }

    /** Adresse Bluetooth de l'autoradio si Android la donne ; sinon le téléphone cherche par le nom. */
    @SuppressLint("HardwareIds", "MissingPermission")
    private fun address(context: Context, adapter: BluetoothAdapter): String? =
        runCatching { Settings.Secure.getString(context.contentResolver, "bluetooth_address") }.getOrNull()
            ?.takeIf { it.isNotBlank() && it != PairingCode.HIDDEN_ADDRESS }
            ?: runCatching { adapter.address }.getOrNull()
}
