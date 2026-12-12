package com.fasosoft.vera.phone

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.sync.PairingCode
import com.fasosoft.vera.databinding.ActivityReadingBinding
import com.fasosoft.vera.support.DiagnosticLog
import com.fasosoft.vera.ui.QrCodes
import com.fasosoft.vera.ui.Reading
import com.fasosoft.vera.ui.SystemScreens
import com.fasosoft.vera.ui.VeraActivity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

private val SEEN = DateTimeFormatter.ofPattern("dd/MM 'à' HH:mm")

/**
 * « Téléphones associés » (v0.67, Vera Mobile M0, ADR 0041) : QR code d'association, état de
 * l'écoute et des liaisons depuis le démarrage, dernier compte rendu d'essai, téléphones associés
 * (un appui pour en retirer un).
 */
class PhonesActivity : VeraActivity() {
    private lateinit var reading: Reading
    private var code: PairingCode? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityReadingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        reading = Reading(this, binding)
        reading.title(R.string.phones_title)
        reading.action(R.string.phones_pair) { pair() }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { PhoneLinkState.status.collect { render(it) } }
        }
    }

    private fun adapter(): BluetoothAdapter? = getSystemService(BluetoothManager::class.java)?.adapter

    @SuppressLint("MissingPermission")
    private fun pair() {
        val adapter = adapter()
        if (adapter?.isEnabled != true) {
            SystemScreens.open(this, Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            return
        }
        val name = runCatching { adapter.name }.getOrNull()
        code = PairingCode.create(getString(R.string.app_name), address(adapter), name).also {
            PairedPhones.create(this, it)
        }
        PhoneServer.start(this)
        DiagnosticLog.info(Area.TELEPHONE, "Téléphone : QR code d'association affiché")
        render(PhoneLinkState.status.value)
    }

    /** Adresse Bluetooth de l'autoradio si Android la donne ; sinon le téléphone cherche par le nom. */
    @SuppressLint("HardwareIds", "MissingPermission")
    private fun address(adapter: BluetoothAdapter): String? =
        runCatching { Settings.Secure.getString(contentResolver, "bluetooth_address") }.getOrNull()
            ?.takeIf { it.isNotBlank() && it != PairingCode.HIDDEN_ADDRESS }
            ?: runCatching { adapter.address }.getOrNull()

    private fun render(status: PhoneLinkStatus) {
        val phones = PairedPhones.list(this)
        // Le QR code a servi : il disparaît
        code = code?.takeIf { shown -> phones.any { it.pairId == shown.pairId && it.pending } }
        reading.clear()
        code?.let(::showCode)
        reading.section(getString(R.string.phones_link))
        reading.row(
            getString(R.string.phones_listening),
            getString(listening(status)),
            if (status.listening) R.attr.veraPositive else R.attr.veraTextSecondary,
        )
        reading.row(
            getString(R.string.phones_session),
            getString(R.string.phones_session_value, status.accepted, status.refused),
        )
        status.lastReport?.let { reading.row(getString(R.string.phones_last_report), it) }
        reading.section(getString(R.string.phones_list))
        val paired = phones.filterNot { it.pending }
        if (paired.isEmpty()) reading.paragraph(getString(R.string.phones_none))
        paired.forEach { phone ->
            reading.row(phone.name.orEmpty(), detail(phone)).setOnClickListener { confirmRemove(phone) }
        }
        reading.section(getString(R.string.phones_about))
        reading.paragraph(getString(R.string.phones_about_text))
    }

    private fun listening(status: PhoneLinkStatus) = when {
        status.listening -> R.string.phones_listening_on
        status.bluetoothOff -> R.string.phones_listening_bluetooth_off
        PairedPhones.any(this) -> R.string.phones_listening_waiting
        else -> R.string.phones_listening_off
    }

    private fun detail(phone: PairedPhone): String {
        val seen = Instant.ofEpochMilli(phone.lastSeenAt).atZone(ZoneId.systemDefault()).format(SEEN)
        return getString(R.string.phones_row_value, seen, phone.connections)
    }

    private fun showCode(shown: PairingCode) {
        reading.section(getString(R.string.phones_scan))
        val size = (QR_DP * resources.displayMetrics.density).toInt()
        reading.binding.content.addView(
            ImageView(this).apply {
                setImageBitmap(QrCodes.bitmap(shown.text()))
                contentDescription = getString(R.string.phones_qr_description)
                layoutParams = LinearLayout.LayoutParams(size, size)
            },
        )
        reading.paragraph(getString(R.string.phones_scan_explain))
        reading.row(getString(R.string.phones_visible), getString(R.string.phones_visible_value))
            .setOnClickListener {
                val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                    .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, VISIBLE_S)
                SystemScreens.open(this, intent)
            }
    }

    private fun confirmRemove(phone: PairedPhone) {
        AlertDialog.Builder(this)
            .setTitle(R.string.phones_remove_title)
            .setMessage(getString(R.string.phones_remove_confirm, phone.name.orEmpty()))
            .setPositiveButton(R.string.phones_remove) { _, _ ->
                PairedPhones.remove(this, phone.pairId)
                if (!PairedPhones.any(this)) PhoneServer.stop()
                DiagnosticLog.info(Area.TELEPHONE, "Téléphone : association retirée par le conducteur")
                render(PhoneLinkState.status.value)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private companion object {
        const val QR_DP = 300
        const val VISIBLE_S = 120
    }
}
