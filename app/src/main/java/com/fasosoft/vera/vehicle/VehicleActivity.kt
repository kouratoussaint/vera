package com.fasosoft.vera.vehicle

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.databinding.ActivityVehicleBinding
import com.fasosoft.vera.feature.obd.VehicleSheet
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.listening.VoiceKeys
import com.fasosoft.vera.service.ObdMonitor
import com.fasosoft.vera.service.ObdStatus
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.NavRail
import com.fasosoft.vera.ui.VeraActivity
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Fiche du véhicule (F15, F16, F20) : lue par l'OBD en moins d'une minute, VIN décodé hors ligne,
 * exportée par fichier ou QR code et importée depuis un fichier.
 */
class VehicleActivity : VeraActivity() {
    private lateinit var binding: ActivityVehicleBinding
    private var readStartedAt: Long? = null

    private val exportFile = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        it?.let(::write)
    }
    private val importFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(::read) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityVehicleBinding.inflate(layoutInflater)
        setContentView(binding.root)
        NavRail.bind(this, binding.rail, NavRail.Destination.ENGINE)
        binding.read.setOnClickListener { readByObd() }
        binding.export.setOnClickListener { exportFile.launch(FILE_NAME) }
        binding.importSheet.setOnClickListener { importFile.launch(arrayOf("application/json", "text/plain", "*/*")) }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { VehicleState.vehicle.collect(::render) }
                launch { VeraState.obd.collect { binding.read.isEnabled = !it.readingVehicle } }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (VoiceKeys.isVoiceKey(keyCode)) {
            ListeningActivity.open(this)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun readByObd() {
        if (VeraState.obd.value.status != ObdStatus.CONNECTED) {
            binding.readStatus.setText(R.string.vehicle_need_obd)
            return
        }
        readStartedAt = SystemClock.elapsedRealtime()
        binding.readStatus.setText(R.string.vehicle_reading)
        VeraService.obdRequest(this, ObdMonitor.Request.READ_VEHICLE)
    }

    private fun render(sheet: VehicleSheet?) {
        readStartedAt?.let { started ->
            val seconds = (SystemClock.elapsedRealtime() - started) / MILLIS_PER_SECOND
            binding.readStatus.text = getString(R.string.vehicle_read_in, seconds)
            readStartedAt = null
        }
        if (sheet == null) {
            binding.summary.setText(R.string.vehicle_empty)
            binding.details.setText(R.string.vehicle_empty_hint)
            binding.qr.setImageDrawable(null)
            return
        }
        val unknown = getString(R.string.vehicle_unknown)
        binding.summary.text =
            listOfNotNull(sheet.make, sheet.modelYear?.toString()).joinToString(" ").ifEmpty { unknown }
        binding.details.text = listOf(
            getString(R.string.vehicle_vin, sheet.vin ?: unknown),
            getString(R.string.vehicle_country, sheet.country ?: unknown),
            getString(R.string.vehicle_fuel, sheet.fuel ?: unknown),
            getString(R.string.vehicle_protocol, sheet.protocol ?: unknown),
            getString(R.string.vehicle_sensors, sheet.supportedPids.size),
            getString(if (sheet.odometerFromObd) R.string.vehicle_odometer_obd else R.string.vehicle_odometer_gps),
        ).joinToString("\n")
        binding.qr.setImageBitmap(qr(sheet.toJson()))
    }

    /** QR code noir sur blanc, lisible par n'importe quel téléphone, quel que soit le thème. */
    private fun qr(text: String): Bitmap {
        val matrix = QRCodeWriter().encode(
            text,
            BarcodeFormat.QR_CODE,
            QR_SIZE,
            QR_SIZE,
            mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
            ),
        )
        val pixels =
            IntArray(QR_SIZE * QR_SIZE) { i -> if (matrix[i % QR_SIZE, i / QR_SIZE]) Color.BLACK else Color.WHITE }
        return Bitmap.createBitmap(pixels, QR_SIZE, QR_SIZE, Bitmap.Config.RGB_565)
    }

    private fun write(uri: Uri) = lifecycleScope.launch {
        val sheet = VehicleState.vehicle.value ?: return@launch
        val ok = withContext(Dispatchers.IO) {
            try {
                contentResolver.openOutputStream(uri)?.use { it.write(sheet.toJson().toByteArray()) } != null
            } catch (_: IOException) {
                false
            }
        }
        Toast.makeText(
            this@VehicleActivity,
            if (ok) R.string.vehicle_exported else R.string.vehicle_file_error,
            Toast.LENGTH_LONG,
        ).show()
    }

    private fun read(uri: Uri) = lifecycleScope.launch {
        val sheet = withContext(Dispatchers.IO) {
            try {
                contentResolver.openInputStream(uri)?.use {
                    it.readBytes().decodeToString()
                }?.let(VehicleSheet::fromJson)
            } catch (_: IOException) {
                null
            }
        }
        sheet?.let(VehicleState::update)
        Toast.makeText(
            this@VehicleActivity,
            if (sheet !=
                null
            ) {
                R.string.vehicle_imported
            } else {
                R.string.vehicle_file_error
            },
            Toast.LENGTH_LONG,
        ).show()
    }

    private companion object {
        const val FILE_NAME = "vera-vehicule.json"
        const val QR_SIZE = 512
        const val MILLIS_PER_SECOND = 1_000
    }
}
