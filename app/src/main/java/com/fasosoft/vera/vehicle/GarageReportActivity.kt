package com.fasosoft.vera.vehicle

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.databinding.ActivityGarageReportBinding
import com.fasosoft.vera.feature.assistant.pro.GarageReport
import com.fasosoft.vera.feature.assistant.pro.GarageReportBuilder
import com.fasosoft.vera.feature.assistant.pro.ReportInput
import com.fasosoft.vera.feature.assistant.pro.ReportLog
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.support.DiagnosticLog
import com.fasosoft.vera.support.ShareKind
import com.fasosoft.vera.support.share
import com.fasosoft.vera.support.tryLaunch
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.QrCodes
import com.fasosoft.vera.ui.VeraActivity
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Rapport pour le garagiste (F29) : à lire à l'écran, à scanner en QR code avec un téléphone,
 * ou à enregistrer en PDF sur une clé USB ou une carte SD.
 */
class GarageReportActivity : VeraActivity() {
    private lateinit var binding: ActivityGarageReportBinding
    private val builder by lazy { GarageReportBuilder.french() }
    private var report: GarageReport? = null

    private val savePdf = registerForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) {
        it?.let(::write)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGarageReportBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.dock.bind(this, DockView.Destination.SETTINGS)
        binding.savePdf.setOnClickListener {
            val name = Garages.garage.value.vehicle.name.replace(Regex("[^\\p{L}\\p{N}]+"), "-").trim('-')
            // v0.30 : sans sélecteur de fichiers (autoradio), le rapport part par Bluetooth ou sur la clé
            if (!savePdf.tryLaunch("rapport-$name-${LocalDate.now()}.pdf")) share(this, ShareKind.REPORT)
        }
        binding.sendBluetooth.setOnClickListener { share(this, ShareKind.REPORT) }
    }

    override fun onResume() {
        super.onResume()
        val current = builder.build(reportInput())
        report = current
        binding.report.text = current.toText()
        binding.qr.setImageBitmap(QrCodes.bitmap(builder.qrText(current), QR_SIZE))
    }

    private fun write(uri: Uri) {
        val current = report ?: return
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    contentResolver.openOutputStream(uri)?.use { ReportPdf(current).write(it) } != null
                } catch (error: IOException) {
                    DiagnosticLog.error(Area.SUIVI, "Rapport PDF impossible", error)
                    false
                }
            }
            if (ok) DiagnosticLog.info(Area.SUIVI, "Rapport garagiste enregistré en PDF")
            Toast.makeText(
                this@GarageReportActivity,
                if (ok) R.string.report_saved else R.string.vehicle_file_error,
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    private companion object {
        const val QR_SIZE = 640
    }
}

/** Ce que lit le rapport : véhicule, fiche, suivi, carnet d'entretien et OBD du moment. */
fun reportInput(): ReportInput {
    val obd = VeraState.obd.value
    return ReportInput(
        vehicleName = Garages.garage.value.vehicle.name,
        sheet = VehicleState.vehicle.value,
        followUp = VeraState.followUp.snapshot.value?.followUp ?: FollowUp(),
        log = VeraState.followUp.log.value.map { ReportLog(it.date, it.taskName, it.km) },
        obd = obd.snapshot,
        pendingCodes = obd.pendingCodes,
        today = LocalDate.now(),
    )
}
