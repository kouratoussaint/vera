package com.fasosoft.vera.ui

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.view.KeyEvent
import android.view.View
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.voice.VoiceStatus
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.ActivityCompatibilityBinding
import com.fasosoft.vera.databinding.ItemCheckBinding
import com.fasosoft.vera.listening.VoiceKeys
import com.fasosoft.vera.obd.BluetoothAccess
import com.fasosoft.vera.service.GpsStatus
import com.fasosoft.vera.service.LocationPermissions
import com.fasosoft.vera.service.MicrophonePermission
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.support.DiagnosticLog
import com.fasosoft.vera.vehicle.VehicleActivity
import com.fasosoft.vera.vehicle.VehicleState
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Assistant de compatibilité (F34), au premier lancement et depuis Réglages : son, micro, GPS,
 * Bluetooth, commande au volant et fiche du véhicule, chacun avec l'action qui le règle.
 */
class CompatibilityActivity : VeraActivity() {
    private lateinit var binding: ActivityCompatibilityBinding
    private val rows = mutableMapOf<Int, ItemCheckBinding>()
    private var steeringKey: Int? = null

    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        VeraService.start(this)
        render()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCompatibilityBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.dock.bind(this, DockView.Destination.SETTINGS)
        listOf(R.string.compat_sound, R.string.compat_mic, R.string.compat_gps).forEach {
            rows[it] =
                row(binding.left, it)
        }
        listOf(R.string.compat_bluetooth, R.string.compat_steering, R.string.compat_vehicle).forEach {
            rows[it] =
                row(binding.right, it)
        }
        binding.done.setOnClickListener {
            VeraPreferences(this).compatibilityDone = true
            finish()
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(VeraState.voice, VeraState.speed, VehicleState.vehicle) { _, _, _ -> }.collect { render() }
            }
        }
    }

    /** La touche vocale du volant est repérée ici au lieu d'ouvrir l'écoute ; toute autre touche est affichée. */
    override val handlesVoiceKey: Boolean = false

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) return super.onKeyDown(keyCode, event)
        steeringKey = keyCode
        DiagnosticLog.info(Area.APP, "Touche reçue : ${KeyEvent.keyCodeToString(keyCode)} ($keyCode)")
        render()
        return true
    }

    private fun row(column: LinearLayout, title: Int): ItemCheckBinding {
        val row = ItemCheckBinding.inflate(layoutInflater, column, false)
        row.title.setText(title)
        column.addView(row.root)
        return row
    }

    private fun render() {
        show(R.string.compat_sound, soundCheck(VeraState.voice.value))
        show(
            R.string.compat_mic,
            if (MicrophonePermission.granted(this)) {
                Check(R.string.compat_mic_ok, R.attr.veraPositive)
            } else {
                Check(R.string.compat_mic_missing, R.attr.veraWarning, R.string.compat_allow) {
                    permission.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
        )
        show(R.string.compat_gps, gpsCheck(VeraState.speed.value.gps))
        show(
            R.string.compat_bluetooth,
            if (BluetoothAccess.adapter(this) != null) {
                Check(R.string.compat_bluetooth_ok, R.attr.veraPositive)
            } else {
                Check(R.string.compat_bluetooth_missing, R.attr.veraTextSecondary)
            },
        )
        val key = steeringKey
        show(
            R.string.compat_steering,
            when {
                key == null -> Check(R.string.compat_steering_wait, R.attr.veraTextSecondary)
                VoiceKeys.isVoiceKey(key) -> Check(R.string.compat_steering_ok, R.attr.veraPositive)
                else -> Check(
                    R.string.compat_steering_other,
                    R.attr.veraWarning,
                    arg = "${KeyEvent.keyCodeToString(key)} ($key)",
                )
            },
        )
        val vehicle = VehicleState.vehicle.value
        show(
            R.string.compat_vehicle,
            if (vehicle != null) {
                Check(
                    R.string.compat_vehicle_ok,
                    R.attr.veraPositive,
                    arg = listOfNotNull(vehicle.make, vehicle.modelYear).joinToString(" "),
                )
            } else {
                Check(R.string.compat_vehicle_missing, R.attr.veraWarning, R.string.compat_open) {
                    startActivity(Intent(this, VehicleActivity::class.java))
                }
            },
        )
    }

    private fun soundCheck(voice: VoiceStatus): Check = when (voice) {
        VoiceStatus.READY -> Check(R.string.compat_sound_ok, R.attr.veraPositive, R.string.compat_test) {
            VeraService.testVoice(this)
        }
        VoiceStatus.MISSING_FRENCH_VOICE -> Check(
            R.string.voice_missing_french,
            R.attr.veraWarning,
            R.string.voice_install,
        ) {
            SystemScreens.open(this, Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
        }
        VoiceStatus.NO_ENGINE -> Check(R.string.voice_no_engine, R.attr.veraDanger)
        VoiceStatus.STARTING -> Check(R.string.voice_starting, R.attr.veraTextSecondary)
    }

    private fun gpsCheck(gps: GpsStatus): Check = when (gps) {
        GpsStatus.OK -> Check(R.string.compat_gps_ok, R.attr.veraPositive)
        GpsStatus.SEARCHING -> Check(R.string.compat_gps_searching, R.attr.veraWarning)
        GpsStatus.DISABLED -> Check(R.string.speed_gps_disabled, R.attr.veraDanger, R.string.speed_enable_gps) {
            SystemScreens.open(this, Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        }
        GpsStatus.NO_PERMISSION -> Check(R.string.speed_no_permission, R.attr.veraDanger, R.string.compat_allow) {
            permission.launch(LocationPermissions.FOREGROUND.first())
        }
    }

    private fun show(key: Int, check: Check) {
        val row = rows[key] ?: return
        row.status.text = if (check.arg != null) getString(check.status, check.arg) else getString(check.status)
        row.status.setTextColor(themeColor(check.color))
        row.action.visibility = if (check.action == null) View.GONE else View.VISIBLE
        check.actionLabel?.let(row.action::setText)
        row.action.setOnClickListener { check.action?.invoke() }
    }

    /** État d'une vérification : texte, couleur d'état et action proposée. */
    private class Check(
        val status: Int,
        val color: Int,
        val actionLabel: Int? = null,
        val arg: String? = null,
        val action: (() -> Unit)? = null,
    )
}
