package com.fasosoft.vera.obd

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.feature.followup.FuelStats
import com.fasosoft.vera.feature.obd.DtcCatalog
import com.fasosoft.vera.feature.obd.ObdSpeech
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.listening.VoiceKeys
import com.fasosoft.vera.service.ObdMonitor
import com.fasosoft.vera.service.Sensor
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.expandTouch
import com.fasosoft.vera.ui.home.HomeFacts
import com.fasosoft.vera.vehicle.GarageReportActivity
import com.fasosoft.vera.vehicle.VehicleState
import java.time.LocalDate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

/**
 * Moteur en direct (F11, F21), d'après la maquette CarboneDiagnostic. Le choix du boîtier OBD
 * reste dans [ObdActivity], ouvert depuis l'état de la liaison.
 */
class EngineActivity : VeraActivity() {
    private lateinit var screen: EngineScreen
    private lateinit var preferences: VeraPreferences
    private val speech by lazy { ObdSpeech.french() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_engine)
        preferences = VeraPreferences(this)
        val root = findViewById<View>(android.R.id.content)
        screen = EngineScreen(root, DtcCatalog.loadFrench())
        findViewById<View>(R.id.back).apply {
            setOnClickListener { finish() }
            expandTouch()
        }
        listOf(R.id.engineLink, R.id.engineSetup).forEach { id ->
            findViewById<View>(id).setOnClickListener { startActivity(Intent(this, ObdActivity::class.java)) }
        }
        listOf(R.id.engineReport, R.id.engineQr).forEach { id ->
            findViewById<View>(id).setOnClickListener { startActivity(Intent(this, GarageReportActivity::class.java)) }
        }
        findViewById<View>(R.id.engineSensors).setOnClickListener { chooseSensors() }
        findViewById<View>(R.id.codeExplain).setOnClickListener {
            val obd = VeraState.obd.value.snapshot
            VeraService.say(this, speech.codes(obd.codes, obd.milOn))
        }
        findViewById<View>(R.id.codeClear).setOnClickListener { clearCodes() }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                merge(
                    VeraState.obd.map { },
                    VeraState.trip.map { },
                    VeraState.followUp.snapshot.map { },
                    VehicleState.vehicle.map { },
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

    private fun render() {
        val obd = VeraState.obd.value
        val trip = VeraState.trip.value
        val fills = VeraState.followUp.snapshot.value?.followUp?.fuel.orEmpty()
        val average = FuelStats.summary(fills, LocalDate.now()).average
        val sheet = VehicleState.vehicle.value
        screen.render(
            EngineUi(
                obd = obd,
                protocol = sheet?.protocol,
                chosen = preferences.engineSensors,
                tripAverage = trip?.liters?.takeIf { trip.km >= MIN_TRIP_KM }?.let { it / trip.km * HUNDRED },
                fillAverage = average,
                rangeKm = HomeFacts.range(obd.snapshot.readings?.fuelLevelPercent, sheet?.tankLiters, average),
            ),
        )
    }

    /** Capteurs à afficher, dans l'ordre de la liste, six au plus. */
    private fun chooseSensors() {
        val all = Sensor.entries
        val labels = all.map { getString(it.labelRes()).lowercase().replaceFirstChar(Char::titlecase) }.toTypedArray()
        val checked = all.map { it in preferences.engineSensors }.toBooleanArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.engine_sensors_title)
            .setMultiChoiceItems(labels, checked) { _, which, isChecked -> checked[which] = isChecked }
            .setPositiveButton(R.string.follow_up_save) { _, _ ->
                preferences.engineSensors = all.filterIndexed { index, _ -> checked[index] }.take(MAX_SENSORS)
                render()
            }
            .setNegativeButton(R.string.follow_up_cancel, null)
            .show()
    }

    /** Effacement des codes seulement à l'arrêt, après confirmation. */
    private fun clearCodes() {
        if ((VeraState.speed.value.speedKmh ?: 0) > 0) {
            Toast.makeText(this, R.string.engine_stop_first, Toast.LENGTH_LONG).show()
            return
        }
        AlertDialog.Builder(this)
            .setMessage(R.string.engine_clear_confirm)
            .setPositiveButton(R.string.engine_clear) { _, _ ->
                VeraService.obdRequest(this, ObdMonitor.Request.CLEAR_CODES)
            }
            .setNegativeButton(R.string.follow_up_cancel, null)
            .show()
    }

    private companion object {
        const val MAX_SENSORS = 6
        const val MIN_TRIP_KM = 0.5
        const val HUNDRED = 100.0
    }
}

private fun Sensor.labelRes(): Int = when (this) {
    Sensor.RPM -> R.string.sensor_rpm
    Sensor.COOLANT -> R.string.sensor_coolant
    Sensor.BATTERY -> R.string.sensor_battery
    Sensor.LOAD -> R.string.sensor_load
    Sensor.CONSUMPTION -> R.string.sensor_consumption
    Sensor.INTAKE -> R.string.sensor_intake
    Sensor.FUEL_LEVEL -> R.string.sensor_fuel
    Sensor.AMBIENT -> R.string.sensor_ambient
}
