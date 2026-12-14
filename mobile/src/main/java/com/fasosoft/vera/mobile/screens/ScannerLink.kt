package com.fasosoft.vera.mobile.screens

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.activity.ComponentActivity
import com.fasosoft.vera.mobile.BluetoothAccess
import com.fasosoft.vera.mobile.BluetoothSwitch
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.databinding.ActivityScannerBinding
import com.fasosoft.vera.mobile.scanner.ScannerPrefs
import com.fasosoft.vera.mobile.scanner.ScannerTarget
import com.fasosoft.vera.mobile.scanner.ScannerWords
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Field
import com.fasosoft.vera.mobile.ui.Icons

/** Les deux moyens de joindre le boîtier : Bluetooth (bonnes chances) et Wi-Fi. */
internal class LinkTools(val access: BluetoothAccess, val bluetooth: BluetoothSwitch, val play: (Sound) -> Unit)

/**
 * Carte « Liaison » de l'écran du boîtier (Vera Mobile 0.9) : Wi-Fi ou Bluetooth au choix, adresse
 * du boîtier Wi-Fi, boîtier Bluetooth parmi ceux associés au téléphone, raccourci vers les réglages
 * d'Android. Le choix est gardé ([ScannerPrefs]).
 */
internal class ScannerLink(
    private val activity: ComponentActivity,
    private val b: ActivityScannerBinding,
    private val tools: LinkTools,
) {
    private val prefs = ScannerPrefs(activity)
    private var chosen = prefs.target

    /** Appelé quand on passe du Wi-Fi au Bluetooth (l'icône du bouton suit). */
    var changed: () -> Unit = {}

    private val address = Field.add(b.wifiPanel, R.string.scanner_address, "", Field.Companion.Kind.ADDRESS)

    init {
        address.text = chosen.address.toString()
        b.kind.setItems(
            listOf(activity.getString(R.string.scanner_wifi), activity.getString(R.string.scanner_bluetooth)),
            if (chosen.wifi) 0 else 1,
        )
        b.kind.onSelect = { index ->
            tools.play(Sound.TAP)
            chosen = chosen.copy(wifi = index == 0)
            show()
            changed()
        }
        show()
    }

    /** Wi-Fi ou Bluetooth, tel que choisi à l'écran. */
    val wifi: Boolean get() = chosen.wifi

    /** Le boîtier choisi, gardé pour la prochaine fois ; null (et le champ en rouge) si l'adresse Wi-Fi est fausse. */
    fun target(): ScannerTarget? {
        val wifi = if (chosen.wifi) ScannerWords.address(address.text) else chosen.address
        address.error(if (wifi == null) activity.getString(R.string.scanner_address_error) else null)
        return wifi?.let { chosen.copy(address = it) }?.also { prefs.target = it }
    }

    /** Relié : on ne garde que le bouton ; détaché : le choix revient. */
    fun collapse(connected: Boolean) {
        val shown = if (connected) View.GONE else View.VISIBLE
        listOf(b.kind, b.linkNote, b.systemSettings).forEach { it.visibility = shown }
        b.wifiPanel.visibility = if (!connected && chosen.wifi) View.VISIBLE else View.GONE
        b.bluetoothPanel.visibility = if (!connected && !chosen.wifi) View.VISIBLE else View.GONE
    }

    /** Liste des boîtiers Bluetooth à jour (retour des réglages d'Android, Bluetooth activé…). */
    fun refresh() {
        if (!chosen.wifi) devices()
    }

    private fun show() {
        collapse(connected = false)
        Icons.lead(b.linkTitle, if (chosen.wifi) R.drawable.ic_vm_box_wifi else R.drawable.ic_vm_box_bluetooth)
        b.linkNote.setText(if (chosen.wifi) R.string.scanner_wifi_note else R.string.scanner_bluetooth_note)
        b.systemSettings.setText(
            if (chosen.wifi) R.string.scanner_wifi_settings else R.string.scanner_bluetooth_settings,
        )
        b.systemSettings.setOnClickListener {
            tools.play(Sound.TAP)
            val action = if (chosen.wifi) Settings.ACTION_WIFI_SETTINGS else Settings.ACTION_BLUETOOTH_SETTINGS
            runCatching { activity.startActivity(Intent(action)) }
        }
        refresh()
    }

    /** Appareils associés au téléphone, ceux qui ressemblent à un boîtier OBD en tête. */
    @SuppressLint("MissingPermission")
    private fun devices() {
        b.bluetoothPanel.removeAllViews()
        when {
            !tools.access.granted() -> row(activity.getString(R.string.scanner_bluetooth_allow), false) {
                tools.access.then(::devices)
            }
            BluetoothSwitch.off(activity) -> row(activity.getString(R.string.bluetooth_turn_on), false) {
                tools.bluetooth.turnOn { devices() }
            }
            else -> {
                val adapter = activity.getSystemService(BluetoothManager::class.java)?.adapter
                val paired = adapter?.bondedDevices.orEmpty()
                    .map { (it.name ?: it.address) to it.address }
                    .sortedWith(compareBy({ !looksLikeObd(it.first) }, { it.first.lowercase() }))
                if (paired.isEmpty()) Rows.note(b.bluetoothPanel, R.string.scanner_bluetooth_none)
                paired.forEach { (name, mac) ->
                    row(name, mac == chosen.device) {
                        chosen = chosen.copy(device = mac, name = name)
                        devices()
                    }
                }
                Rows.note(b.bluetoothPanel, R.string.scanner_bluetooth_ble)
            }
        }
    }

    private fun row(text: String, selected: Boolean, click: () -> Unit) {
        val row = LayoutInflater.from(activity).inflate(R.layout.item_choice, b.bluetoothPanel, false) as TextView
        row.text = text
        row.isSelected = selected
        row.setOnClickListener {
            tools.play(Sound.TAP)
            click()
        }
        b.bluetoothPanel.addView(row)
    }

    private fun looksLikeObd(name: String) = OBD_NAMES.any { name.contains(it, ignoreCase = true) }

    private companion object {
        val OBD_NAMES = listOf("OBD", "ELM", "V-LINK", "VLINK", "VGATE", "ICAR", "KONNWEI", "VEEPEAK", "CAR")
    }
}
