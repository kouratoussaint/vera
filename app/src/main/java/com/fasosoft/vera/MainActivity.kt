package com.fasosoft.vera

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.view.KeyEvent
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.LayoutClockBinding
import com.fasosoft.vera.databinding.LayoutDrivingBinding
import com.fasosoft.vera.databinding.LayoutSpeedAlertBinding
import com.fasosoft.vera.feature.greeting.GreetingBuilder
import com.fasosoft.vera.feature.greeting.GreetingPhrases
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings
import com.fasosoft.vera.followup.FollowUpActivity
import com.fasosoft.vera.fuel.FuelActivity
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.listening.VoiceKeys
import com.fasosoft.vera.obd.EngineActivity
import com.fasosoft.vera.service.ListeningState
import com.fasosoft.vera.service.LiveSpeed
import com.fasosoft.vera.service.LocationPermissions
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.ClockScreen
import com.fasosoft.vera.ui.CompatibilityActivity
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.DrivingScreen
import com.fasosoft.vera.ui.SystemScreens
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.home.HomeNotice
import com.fasosoft.vera.ui.home.HomeScreen
import com.fasosoft.vera.ui.home.HomeUi
import com.fasosoft.vera.ui.themeResource
import com.fasosoft.vera.vehicle.Garages
import com.fasosoft.vera.vehicle.VehicleState
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

/**
 * Accueil : une mise en page par thème (maquettes du Labo, `?attr/veraHomeLayout`), une seule
 * logique ([HomeScreen]). Par-dessus : écran de conduite (F27), écran de veille (F31) et alerte.
 */
class MainActivity : VeraActivity() {
    private lateinit var preferences: VeraPreferences
    private lateinit var home: HomeScreen
    private lateinit var driving: DrivingScreen
    private lateinit var clock: ClockScreen
    private lateinit var alert: LayoutSpeedAlertBinding
    private val greetings by lazy { GreetingBuilder(GreetingPhrases.loadFrench()) }
    private val speedPhrases by lazy { SpeedPhrases.loadFrench() }

    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
    private val locationPermission =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { VeraService.start(this) }
    private val backgroundLocationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { VeraService.start(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = layoutInflater.inflate(themeResource(R.attr.veraHomeLayout), null)
        setContentView(root)
        preferences = VeraPreferences(this)
        home = HomeScreen(root, greetings, { ListeningActivity.open(this) }, ::onNotice)
        root.findViewById<DockView>(R.id.dock).bind(this, DockView.Destination.HOME, withTalk = !home.hasTalkButton)
        driving =
            DrivingScreen(LayoutDrivingBinding.bind(root.findViewById(R.id.driving))) { ListeningActivity.open(this) }
        clock = ClockScreen(LayoutClockBinding.bind(root.findViewById(R.id.clock)), greetings)
        alert = LayoutSpeedAlertBinding.bind(root.findViewById(R.id.alert))
        alert.alertChangeProfile.setOnClickListener { VeraState.updateSpeedSettings(SpeedSettings::withNextProfile) }
        links(root)

        SystemScreens.askNotifications(this, notificationPermission)
        if (!LocationPermissions.hasPrecise(this)) locationPermission.launch(LocationPermissions.FOREGROUND)
        VeraService.start(this)
        observeState()
        // F34 : au premier lancement, l'assistant vérifie que l'autoradio convient
        if (!preferences.compatibilityDone && savedInstanceState == null) {
            startActivity(Intent(this, CompatibilityActivity::class.java))
        }
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        clock.touched()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (VoiceKeys.isVoiceKey(keyCode)) {
            ListeningActivity.open(this)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    merge(
                        VeraState.speed.map { },
                        VeraState.speedSettings.map { },
                        VeraState.obd.map { },
                        VeraState.trip.map { },
                        VeraState.followUp.snapshot.map { },
                        VeraState.voice.map { },
                        VeraState.listening.map { },
                        Garages.garage.map { },
                        VehicleState.vehicle.map { },
                    ).collect { refresh() }
                }
                // L'heure avance, l'écran de conduite se referme sans GPS, l'écran de veille s'ouvre
                launch {
                    while (true) {
                        delay(TICK_MS)
                        refresh()
                    }
                }
            }
        }
    }

    /** Chaque bloc de l'accueil mène à son écran : carburant, suivi, moteur, santé. */
    private fun links(root: View) {
        mapOf(
            R.id.homeFuelPanel to FuelActivity::class.java,
            R.id.homeMaintenancePanel to FollowUpActivity::class.java,
            R.id.homeDeadlinePanel to FollowUpActivity::class.java,
            R.id.homeEnginePanel to EngineActivity::class.java,
            R.id.homeStats to EngineActivity::class.java,
            R.id.homeChipObd to EngineActivity::class.java,
        ).forEach { (id, screen) ->
            root.findViewById<View>(id)?.setOnClickListener { startActivity(Intent(this, screen)) }
        }
    }

    private fun refresh() {
        val live = VeraState.speed.value
        val settings = VeraState.speedSettings.value
        home.render(state(live, settings))
        val shown = driving.render(live, settings, preferences.drivingMode)
        clock.render(preferences.screenSaver, live.speedKmh, shown)
        showAlert(live, settings)
    }

    private fun state(live: LiveSpeed, settings: SpeedSettings) = HomeUi(
        now = LocalDateTime.now(),
        firstName = Garages.firstName,
        speedKmh = live.speedKmh,
        settings = settings,
        alerting = live.alerting && settings.enabled,
        gps = live.gps,
        obd = VeraState.obd.value,
        trip = VeraState.trip.value,
        followUp = VeraState.followUp.snapshot.value?.followUp,
        tankLiters = VehicleState.vehicle.value?.tankLiters,
        voice = VeraState.voice.value,
        wakeWord = preferences.wakeWordEnabled,
        backgroundLocation = LocationPermissions.hasBackground(this),
        listening = VeraState.listening.value is ListeningState.Listening,
    )

    private fun onNotice(notice: HomeNotice) = when (notice) {
        HomeNotice.LOCATION_PERMISSION -> locationPermission.launch(LocationPermissions.FOREGROUND)
        HomeNotice.GPS_OFF -> SystemScreens.open(this, Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        HomeNotice.FRENCH_VOICE -> SystemScreens.open(this, Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
        HomeNotice.BACKGROUND_LOCATION ->
            backgroundLocationPermission.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
    }

    private fun showAlert(live: LiveSpeed, settings: SpeedSettings) {
        val speed = live.speedKmh
        val visible = live.alerting && settings.enabled && speed != null
        alert.root.visibility = if (visible) View.VISIBLE else View.GONE
        if (!visible) return
        val profile = settings.activeProfile
        alert.alertSpeed.text = speed.toString()
        alert.alertLimit.text = getString(R.string.alert_limit, profile.limitKmh, profile.name)
        alert.alertQuote.text = getString(R.string.alert_quote, speedPhrases.alert(speed, profile.limitKmh))
    }

    private companion object {
        const val TICK_MS = 5_000L
    }
}
