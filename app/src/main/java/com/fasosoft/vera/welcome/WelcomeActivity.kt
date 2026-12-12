package com.fasosoft.vera.welcome

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import com.fasosoft.vera.BuildConfig
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.data.followup.setOdometer
import com.fasosoft.vera.databinding.ActivityWelcomeBinding
import com.fasosoft.vera.followup.FollowUpDialogs
import com.fasosoft.vera.followup.FollowUpTexts
import com.fasosoft.vera.launcher.LauncherMode
import com.fasosoft.vera.obd.ObdActivity
import com.fasosoft.vera.service.LocationPermissions
import com.fasosoft.vera.service.MicrophonePermission
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.support.BackupActivity
import com.fasosoft.vera.support.DiagnosticLog
import com.fasosoft.vera.support.DriveActivity
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.stateColor
import com.fasosoft.vera.vehicle.VehicleActivity
import java.time.LocalDate

/**
 * Démarrage guidé (v0.45) au premier lancement, et depuis Réglages › Diagnostic : restauration
 * d'une sauvegarde (v0.56), écran d'accueil, autorisations expliquées, micro, boîtier OBD,
 * véhicule. Chaque autorisation est demandée ici,
 * à l'étape où elle sert, avec sa raison ; aucune étape n'est obligatoire.
 */
class WelcomeActivity : VeraActivity() {
    private lateinit var binding: ActivityWelcomeBinding
    private lateinit var preferences: VeraPreferences
    private var index = 0

    private val location = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        VeraService.start(this)
        render()
    }
    private val single = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        VeraService.start(this)
        render()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWelcomeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        preferences = VeraPreferences(this)
        index = savedInstanceState?.getInt(STATE_INDEX) ?: 0
        binding.welcomeBack.setOnClickListener { go(index - 1) }
        binding.welcomeNext.setOnClickListener {
            if (index == WelcomeStep.entries.lastIndex) done() else go(index + 1)
        }
        binding.welcomeSkip.setOnClickListener { done() }
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_INDEX, index)
    }

    private fun go(to: Int) {
        index = to.coerceIn(0, WelcomeStep.entries.lastIndex)
        render()
    }

    private fun render() {
        val step = WelcomeStep.entries[index]
        binding.welcomeStep.text = getString(R.string.welcome_step, index + 1, WelcomeStep.entries.size)
        binding.welcomeIcon.setImageResource(step.icon)
        binding.welcomeHeading.setText(step.heading)
        binding.welcomeText.setText(step.text)
        val state = when (step) {
            WelcomeStep.RESTORE -> restoreState()
            WelcomeStep.LAUNCHER -> launcherState()
            WelcomeStep.PERMISSIONS -> permissionsState()
            WelcomeStep.MICROPHONE -> microphoneState()
            WelcomeStep.OBD -> obdState()
            WelcomeStep.VEHICLE -> vehicleState()
        }
        binding.welcomeState.text = state.state
        binding.welcomeState.stateColor(state.color)
        binding.welcomeAction.visibility = if (state.action == null) View.GONE else View.VISIBLE
        state.action?.let(binding.welcomeAction::setText)
        binding.welcomeAction.setOnClickListener { state.onAction() }
        binding.welcomeSecond.visibility = if (state.second == null) View.GONE else View.VISIBLE
        state.second?.let(binding.welcomeSecond::setText)
        binding.welcomeSecond.setOnClickListener { state.onSecond() }
        binding.welcomeBack.visibility = if (index == 0) View.INVISIBLE else View.VISIBLE
        binding.welcomeNext.setText(
            if (index == WelcomeStep.entries.lastIndex) R.string.welcome_done else R.string.welcome_next,
        )
    }

    /** v0.56 : déjà utilisé Vera ? Reprendre une sauvegarde de la clé USB ou de Google Drive. */
    private fun restoreState(): StepState = StepState(
        getString(R.string.welcome_restore_state),
        R.attr.veraTextSecondary,
        R.string.welcome_restore_key,
        { startActivity(Intent(this, BackupActivity::class.java)) },
        R.string.welcome_restore_drive,
        { startActivity(Intent(this, DriveActivity::class.java)) },
    )

    private fun launcherState(): StepState = if (LauncherMode.isDefault(this)) {
        StepState(getString(R.string.welcome_launcher_on), R.attr.veraPositive)
    } else {
        StepState(getString(R.string.welcome_launcher_off), R.attr.veraTextSecondary, R.string.welcome_launcher_go, {
            LauncherMode.enable(this)
        })
    }

    private fun permissionsState(): StepState = when {
        !LocationPermissions.hasPrecise(this) ->
            StepState(getString(R.string.welcome_location_off), R.attr.veraWarning, R.string.welcome_allow, {
                val notifications = listOf(Manifest.permission.POST_NOTIFICATIONS)
                    .filter { Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU }
                location.launch(LocationPermissions.FOREGROUND + notifications)
            })
        !LocationPermissions.hasBackground(this) ->
            StepState(getString(R.string.welcome_location_background), R.attr.veraWarning, R.string.welcome_always, {
                single.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            })
        else -> StepState(getString(R.string.welcome_location_on), R.attr.veraPositive)
    }

    private fun microphoneState(): StepState = if (MicrophonePermission.granted(this)) {
        StepState(getString(R.string.welcome_mic_on), R.attr.veraPositive, R.string.welcome_mic_test, {
            VeraService.testVoice(this)
        })
    } else {
        StepState(getString(R.string.welcome_mic_off), R.attr.veraWarning, R.string.welcome_mic_allow, {
            single.launch(Manifest.permission.RECORD_AUDIO)
        })
    }

    private fun obdState(): StepState = StepState(
        getString(if (preferences.obdEnabled) R.string.welcome_obd_on else R.string.welcome_obd_off),
        if (preferences.obdEnabled) R.attr.veraPositive else R.attr.veraTextSecondary,
        R.string.welcome_obd_go,
        { startActivity(Intent(this, ObdActivity::class.java)) },
    )

    private fun vehicleState(): StepState {
        val km = VeraState.followUp.snapshot.value?.followUp?.odometer?.estimateKm
        val texts = FollowUpTexts(this)
        return StepState(
            km?.let {
                getString(R.string.welcome_vehicle_km, texts.km(it))
            } ?: getString(R.string.welcome_vehicle_none),
            if (km != null) R.attr.veraPositive else R.attr.veraTextSecondary,
            R.string.welcome_vehicle_go,
            {
                FollowUpDialogs(this, texts).odometer(km) {
                    VeraState.followUp.setOdometer(it, LocalDate.now())
                    binding.root.postDelayed(::render, REFRESH_MS)
                }
            },
            R.string.welcome_vehicle_sheet,
            { startActivity(Intent(this, VehicleActivity::class.java)) },
        )
    }

    /** Fin (ou « plus tard ») : le démarrage guidé ne se rouvre plus tout seul. */
    private fun done() {
        preferences.welcomeDone = true
        preferences.compatibilityDone = true
        preferences.lastSeenVersion = BuildConfig.VERSION_NAME
        DiagnosticLog.info(Area.APP, "Démarrage guidé terminé à l'étape ${index + 1}")
        VeraService.start(this)
        finish()
    }

    private companion object {
        const val STATE_INDEX = "step"
        const val REFRESH_MS = 600L
    }
}
