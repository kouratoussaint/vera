package com.fasosoft.vera.vehicle

import android.app.AlertDialog
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.listening.VoiceKeys
import com.fasosoft.vera.service.ObdMonitor
import com.fasosoft.vera.service.ObdStatus
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.expandTouch
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * « Mon véhicule », santé (F19, F22), d'après la maquette FasoVehicule : choix du véhicule,
 * points de contrôle, score sur 100, papiers et échéances, fiche technique.
 */
class VehicleHealthActivity : VeraActivity() {
    private lateinit var screen: HealthScreen
    private lateinit var editor: SheetEditor
    private val exportFile = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        it?.let(::write)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_vehicle_health)
        editor = SheetEditor(this)
        screen = HealthScreen(findViewById(android.R.id.content), editor::edit)
        findViewById<View>(R.id.back).apply {
            setOnClickListener { finish() }
            expandTouch()
        }
        findViewById<View>(R.id.healthVehicle).setOnClickListener { chooseVehicle() }
        findViewById<View>(R.id.healthAdd).setOnClickListener {
            startActivity(android.content.Intent(this, GarageActivity::class.java))
        }
        findViewById<View>(R.id.healthRead).setOnClickListener {
            if (VeraState.obd.value.status == ObdStatus.CONNECTED) {
                VeraService.obdRequest(this, ObdMonitor.Request.READ_VEHICLE)
                startActivity(android.content.Intent(this, VehicleActivity::class.java))
            } else {
                Toast.makeText(this, R.string.health_need_obd, Toast.LENGTH_LONG).show()
            }
        }
        findViewById<View>(R.id.healthDictate).setOnClickListener { ListeningActivity.open(this) }
        findViewById<View>(R.id.healthExport).setOnClickListener { editor.showQr { exportFile.launch(FILE_NAME) } }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                merge(
                    VehicleState.vehicle.map { },
                    VeraState.obd.map { },
                    VeraState.followUp.snapshot.map { },
                    Garages.garage.map { },
                ).collect { render() }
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

    private fun render() = screen.render(
        HealthUi(
            vehicleName = Garages.garage.value.vehicle.name,
            sheet = VehicleState.vehicle.value,
            followUp = VeraState.followUp.snapshot.value?.followUp ?: FollowUp(),
            obd = VeraState.obd.value,
            today = LocalDate.now(),
        ),
    )

    /** Liste des véhicules du garage (F19) : en choisir un passe à son carnet et à sa fiche. */
    private fun chooseVehicle() {
        val garage = Garages.garage.value
        AlertDialog.Builder(this)
            .setTitle(R.string.health_choose_vehicle)
            .setSingleChoiceItems(
                garage.vehicles.map { it.name }.toTypedArray(),
                garage.vehicles.indexOfFirst { it.id == garage.activeVehicleId },
            ) { dialog, which ->
                Garages.update { it.selectVehicle(garage.vehicles[which].id) }
                dialog.dismiss()
            }
            .show()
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
            this@VehicleHealthActivity,
            if (ok) R.string.vehicle_exported else R.string.vehicle_file_error,
            Toast.LENGTH_LONG,
        ).show()
    }

    private companion object {
        const val FILE_NAME = "vera-vehicule.json"
    }
}
