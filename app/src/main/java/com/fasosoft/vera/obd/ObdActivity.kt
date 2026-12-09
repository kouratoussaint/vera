package com.fasosoft.vera.obd

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.view.KeyEvent
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.text.inSpans
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.ActivityObdBinding
import com.fasosoft.vera.feature.followup.FuelSpeech
import com.fasosoft.vera.feature.obd.DtcCatalog
import com.fasosoft.vera.feature.obd.EngineReadings
import com.fasosoft.vera.feature.obd.WifiAddress
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.listening.VoiceKeys
import com.fasosoft.vera.service.ObdMonitor
import com.fasosoft.vera.service.ObdStatus
import com.fasosoft.vera.service.ObdUiState
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.NavRail
import com.fasosoft.vera.ui.SystemScreens
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.vehicle.VehicleActivity
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.launch

/** Moteur (F11) : choix du boîtier ELM327, mesures en direct et codes défaut expliqués. */
class ObdActivity : VeraActivity() {
    private lateinit var binding: ActivityObdBinding
    private lateinit var preferences: VeraPreferences
    private val catalog by lazy { DtcCatalog.loadFrench() }
    private val numbers = NumberFormat.getIntegerInstance(Locale.FRENCH)

    private val bluetoothPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        VeraService.start(this)
        if (it) chooseDevice()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityObdBinding.inflate(layoutInflater)
        setContentView(binding.root)
        preferences = VeraPreferences(this)
        NavRail.bind(this, binding.rail, NavRail.Destination.ENGINE)

        binding.enabled.isChecked = preferences.obdEnabled
        binding.enabled.setOnCheckedChangeListener { _, checked ->
            preferences.obdEnabled = checked
            VeraService.start(this)
        }
        binding.choose.setOnClickListener {
            if (BluetoothAccess.granted(this)) {
                chooseDevice()
            } else {
                bluetoothPermission.launch(Manifest.permission.BLUETOOTH_CONNECT)
            }
        }
        binding.bluetooth.setOnClickListener { SystemScreens.open(this, Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
        binding.transportBluetooth.setOnClickListener { selectTransport(VeraPreferences.TRANSPORT_BLUETOOTH) }
        binding.transportWifi.setOnClickListener { selectTransport(VeraPreferences.TRANSPORT_WIFI) }
        binding.wifiSettings.setOnClickListener { SystemScreens.open(this, Intent(Settings.ACTION_WIFI_SETTINGS)) }
        binding.wifiSave.setOnClickListener { saveWifi() }
        preferences.obdWifi?.let {
            binding.wifiHost.setText(it.host)
            binding.wifiPort.setText(it.port.toString())
        }
        binding.readCodes.setOnClickListener { VeraService.obdRequest(this, ObdMonitor.Request.READ_CODES) }
        binding.clearCodes.setOnClickListener { confirmClear() }
        binding.vehicle.setOnClickListener { startActivity(Intent(this, VehicleActivity::class.java)) }
        showDevice()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { VeraState.obd.collect(::render) }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (VoiceKeys.isVoiceKey(keyCode)) {
            ListeningActivity.open(this)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun render(state: ObdUiState) {
        val wifi = preferences.obdTransport == VeraPreferences.TRANSPORT_WIFI
        val (text, color) = if (wifi && state.status == ObdStatus.UNREACHABLE) {
            R.string.obd_status_unreachable_wifi to R.attr.veraWarning
        } else {
            state.status.display()
        }
        binding.status.setText(text)
        binding.status.setTextColor(themeColor(color))

        showReadings(state.snapshot.readings.takeIf { state.status == ObdStatus.CONNECTED })

        binding.codes.text = codesText(state)
        val pending = state.pendingCodes.orEmpty()
        binding.pending.visibility = if (pending.isEmpty()) View.GONE else View.VISIBLE
        binding.pending.text = getString(R.string.obd_pending, pending.joinToString(", "))
        val connected = state.status == ObdStatus.CONNECTED
        binding.readCodes.isEnabled = connected
        binding.clearCodes.isEnabled = connected && !state.snapshot.codes.isNullOrEmpty()
    }

    private fun showReadings(readings: EngineReadings?) {
        val unknown = getString(R.string.obd_value_unknown)
        binding.coolant.text = readings?.coolantC?.let { getString(R.string.obd_value_coolant, it) } ?: unknown
        binding.rpm.text = readings?.rpm?.let { getString(R.string.obd_value_rpm, numbers.format(it)) } ?: unknown
        binding.voltage.text = readings?.voltage
            ?.let { getString(R.string.obd_value_voltage, String.format(Locale.FRENCH, "%.1f", it)) } ?: unknown
        binding.load.text = readings?.loadPercent?.let { getString(R.string.obd_value_load, it) } ?: unknown
        binding.instant.text =
            readings?.instantL100?.let { getString(R.string.obd_value_instant, FuelSpeech.decimal(it)) }
                ?: readings?.fuelRateLh?.let { getString(R.string.obd_value_rate, FuelSpeech.decimal(it)) } ?: unknown
    }

    private fun codesText(state: ObdUiState): CharSequence {
        val codes = state.snapshot.codes
        return when {
            codes == null -> getString(R.string.obd_codes_unknown)
            codes.isEmpty() && state.snapshot.milOn -> getString(R.string.obd_codes_mil)
            codes.isEmpty() -> getString(R.string.obd_codes_none)
            else -> explained(codes)
        }
    }

    private fun explained(codes: List<String>): CharSequence {
        val text = SpannableStringBuilder()
        codes.map(catalog::explain).forEachIndexed { index, dtc ->
            if (index > 0) text.append('\n')
            val color = themeColor(if (dtc.serious) R.attr.veraDanger else R.attr.veraWarning)
            text.inSpans(ForegroundColorSpan(color)) { append(dtc.code) }
            text.append(" : ").append(dtc.description)
        }
        return text
    }

    private fun chooseDevice() {
        val devices = BluetoothAccess.pairedDevices(this)
        if (devices.isEmpty()) {
            AlertDialog.Builder(this).setMessage(R.string.obd_no_paired)
                .setPositiveButton(R.string.obd_bluetooth_settings) { _, _ ->
                    SystemScreens.open(this, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                }
                .setNegativeButton(R.string.follow_up_cancel, null)
                .show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.obd_choose)
            .setItems(devices.map { "${it.name}  (${it.address})" }.toTypedArray()) { _, index ->
                preferences.obdAddress = devices[index].address
                preferences.obdName = devices[index].name
                preferences.obdEnabled = true
                binding.enabled.isChecked = true
                showDevice()
                VeraService.start(this)
            }
            .show()
    }

    private fun confirmClear() {
        AlertDialog.Builder(this)
            .setMessage(R.string.obd_clear_confirm)
            .setPositiveButton(R.string.obd_clear) { _, _ ->
                VeraService.obdRequest(this, ObdMonitor.Request.CLEAR_CODES)
            }
            .setNegativeButton(R.string.follow_up_cancel, null)
            .show()
    }

    private fun showDevice() {
        val wifi = preferences.obdTransport == VeraPreferences.TRANSPORT_WIFI
        binding.transportBluetooth.isActivated = !wifi
        binding.transportWifi.isActivated = wifi
        binding.bluetoothGroup.visibility = if (wifi) View.GONE else View.VISIBLE
        binding.wifiGroup.visibility = if (wifi) View.VISIBLE else View.GONE
        binding.wifiButtons.visibility = binding.wifiGroup.visibility
        binding.hint.setText(if (wifi) R.string.obd_hint_wifi else R.string.obd_hint)
        binding.device.text = when {
            wifi -> preferences.obdWifi?.let { getString(R.string.obd_device_wifi, it.toString()) }
                ?: getString(R.string.obd_wifi_auto)
            else -> preferences.obdName?.let { getString(R.string.obd_device, it) } ?: getString(R.string.obd_no_device)
        }
    }

    private fun selectTransport(transport: String) {
        preferences.obdTransport = transport
        showDevice()
        VeraService.start(this)
    }

    /** Adresse vide : adresses courantes ; sinon une adresse du réseau local, vérifiée. */
    private fun saveWifi() {
        val host = binding.wifiHost.text.toString().trim()
        val port = binding.wifiPort.text.toString().trim().ifEmpty { WifiAddress.DEFAULT_PORT.toString() }
        val address = WifiAddress.parse(host, port)
        if (host.isNotEmpty() && address == null) {
            Toast.makeText(this, R.string.obd_wifi_invalid, Toast.LENGTH_LONG).show()
            return
        }
        preferences.obdWifi = address
        preferences.obdEnabled = true
        binding.enabled.isChecked = true
        showDevice()
        Toast.makeText(this, R.string.obd_wifi_saved, Toast.LENGTH_SHORT).show()
        VeraService.start(this)
    }
}

/** Texte et couleur de l'état de la liaison. */
private fun ObdStatus.display(): Pair<Int, Int> = when (this) {
    ObdStatus.OFF -> R.string.obd_status_off to R.attr.veraTextSecondary
    ObdStatus.NOT_CONFIGURED -> R.string.obd_status_not_configured to R.attr.veraWarning
    ObdStatus.NO_PERMISSION -> R.string.obd_status_no_permission to R.attr.veraWarning
    ObdStatus.CONNECTING -> R.string.obd_status_connecting to R.attr.veraTextSecondary
    ObdStatus.CONNECTED -> R.string.obd_status_connected to R.attr.veraPositive
    ObdStatus.NO_CAR -> R.string.obd_status_no_car to R.attr.veraWarning
    ObdStatus.UNREACHABLE -> R.string.obd_status_unreachable to R.attr.veraWarning
}
