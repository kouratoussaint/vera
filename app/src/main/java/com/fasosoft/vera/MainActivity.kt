package com.fasosoft.vera

import android.Manifest
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.view.KeyEvent
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.audio.AudioSettingsActivity
import com.fasosoft.vera.core.voice.VoiceStatus
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.ActivityMainBinding
import com.fasosoft.vera.feature.followup.renameDriver
import com.fasosoft.vera.feature.greeting.GreetingBuilder
import com.fasosoft.vera.feature.greeting.GreetingPhrases
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.listening.VoiceKeys
import com.fasosoft.vera.service.GpsStatus
import com.fasosoft.vera.service.LiveSpeed
import com.fasosoft.vera.service.LocationPermissions
import com.fasosoft.vera.service.MicrophonePermission
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.service.label
import com.fasosoft.vera.support.DiagnosticActivity
import com.fasosoft.vera.support.UpdateActivity
import com.fasosoft.vera.ui.ClockScreen
import com.fasosoft.vera.ui.CompatibilityActivity
import com.fasosoft.vera.ui.DrivingScreen
import com.fasosoft.vera.ui.NavRail
import com.fasosoft.vera.ui.SystemScreens
import com.fasosoft.vera.ui.ThemeSettingsActivity
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.vehicle.Garages
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Écran d'accueil : salutation, heure, vitesse en direct, état de la voix, prénom et alerte. */
class MainActivity : VeraActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var preferences: VeraPreferences
    private lateinit var driving: DrivingScreen
    private lateinit var clock: ClockScreen
    private val greetings by lazy { GreetingBuilder(GreetingPhrases.loadFrench()) }
    private val speedPhrases by lazy { SpeedPhrases.loadFrench() }

    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
    private val locationPermission =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { VeraService.start(this) }
    private val wakeWordMicrophone = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        VeraService.setWakeWord(this, granted)
        if (!granted) binding.wakeWord.isChecked = false
    }
    private val backgroundLocationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { VeraService.start(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        preferences = VeraPreferences(this)
        NavRail.bind(this, binding.rail, NavRail.Destination.HOME)

        binding.firstName.setText(Garages.firstName)
        binding.saveFirstName.setOnClickListener { saveFirstName() }
        binding.talk.setOnClickListener { ListeningActivity.open(this) }
        driving = DrivingScreen(binding.driving) { ListeningActivity.open(this) }
        clock = ClockScreen(binding.clock, greetings)
        binding.voiceSound.setOnClickListener { startActivity(Intent(this, AudioSettingsActivity::class.java)) }
        binding.themeButton.text = getString(R.string.theme_card_button, getString(preferences.theme.label))
        binding.themeButton.setOnClickListener { startActivity(Intent(this, ThemeSettingsActivity::class.java)) }
        binding.diagnosticButton.setOnClickListener { startActivity(Intent(this, DiagnosticActivity::class.java)) }
        binding.updateButton.setOnClickListener { startActivity(Intent(this, UpdateActivity::class.java)) }
        binding.speedProfile.setOnClickListener { nextProfile() }
        binding.alert.alertChangeProfile.setOnClickListener { nextProfile() }
        binding.version.text = getString(R.string.version_label, BuildConfig.VERSION_NAME)
        binding.wakeWord.isChecked = preferences.wakeWordEnabled
        binding.wakeWord.setOnCheckedChangeListener { _, checked -> onWakeWordToggled(checked) }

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
        refreshHeader()
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { VeraState.voice.collect(::showVoiceStatus) }
                launch { VeraState.wakeWordActive.collect(::showWakeWord) }
                // F19 : un autre conducteur, c'est un autre prénom
                launch {
                    Garages.garage.map { it.driver }.distinctUntilChanged().collect { driver ->
                        binding.firstName.setText(driver.firstName)
                        refreshHeader()
                    }
                }
                launch {
                    combine(VeraState.speed, VeraState.speedSettings, ::Pair).collect { (live, settings) ->
                        showSpeed(live, settings)
                        val shown = driving.render(live, settings, preferences.drivingMode)
                        clock.render(preferences.screenSaver, live.speedKmh, shown)
                        showAlert(live, settings)
                    }
                }
                // Sans nouvelle vitesse (GPS perdu), l'écran de conduite doit pouvoir se refermer ;
                // l'écran de veille (F31) s'ouvre et son heure avance
                launch {
                    while (true) {
                        delay(DRIVING_CHECK_MS)
                        val live = VeraState.speed.value
                        val shown = driving.render(live, VeraState.speedSettings.value, preferences.drivingMode)
                        clock.render(preferences.screenSaver, live.speedKmh, shown)
                    }
                }
            }
        }
    }

    private fun nextProfile() = VeraState.updateSpeedSettings(SpeedSettings::withNextProfile)

    private fun refreshHeader() {
        val now = LocalDateTime.now()
        binding.greetingTitle.text = greetings.title(Garages.firstName, now)
        binding.dateLine.text = greetings.dateWords(now.toLocalDate()).replaceFirstChar(Char::titlecase)
    }

    private fun saveFirstName() {
        val name = binding.firstName.text.toString()
        Garages.update { it.renameDriver(it.activeDriverId, name) }
        refreshHeader()
        Toast.makeText(this, R.string.first_name_saved, Toast.LENGTH_SHORT).show()
    }

    // --- Vitesse ---

    private fun showSpeed(live: LiveSpeed, settings: SpeedSettings) {
        val profile = settings.activeProfile
        binding.speedProfile.text = getString(R.string.speed_profile_chip, profile.name, profile.limitKmh)
        binding.speedLimit.text = getString(R.string.speed_limit, profile.limitKmh)
        binding.speedValue.text = live.speedKmh?.toString() ?: getString(R.string.speed_no_value)

        val speed = live.speedKmh ?: 0
        binding.speedBar.progress = (speed * PERCENT / profile.limitKmh).coerceAtMost(PERCENT)
        val barColor = when {
            speed > profile.limitKmh + settings.toleranceKmh -> R.attr.veraDanger
            speed > profile.limitKmh -> R.attr.veraWarning
            else -> R.attr.veraPositive
        }
        binding.speedBar.progressTintList = ColorStateList.valueOf(themeColor(barColor))

        val status = when {
            live.gps == GpsStatus.NO_PERMISSION -> R.string.speed_no_permission
            live.gps == GpsStatus.DISABLED -> R.string.speed_gps_disabled
            live.fromObd -> R.string.speed_from_obd
            live.gps == GpsStatus.SEARCHING -> R.string.speed_searching
            !settings.enabled -> R.string.speed_alerts_off
            else -> null
        }
        binding.speedStatus.visibility = if (status == null) View.GONE else View.VISIBLE
        status?.let(binding.speedStatus::setText)
        showSpeedAction(live.gps)
    }

    private fun showSpeedAction(gps: GpsStatus) {
        val action: Pair<Int, () -> Unit>? = when {
            gps == GpsStatus.NO_PERMISSION ->
                R.string.speed_allow_location to { locationPermission.launch(LocationPermissions.FOREGROUND) }
            gps == GpsStatus.DISABLED ->
                R.string.speed_enable_gps to
                    { SystemScreens.open(this, Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
            !LocationPermissions.hasBackground(this) ->
                R.string.speed_allow_background to {
                    backgroundLocationPermission.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                }
            else -> null
        }
        binding.speedAction.visibility = if (action == null) View.GONE else View.VISIBLE
        action?.let { (label, onClick) ->
            binding.speedAction.setText(label)
            binding.speedAction.setOnClickListener { onClick() }
        }
    }

    private fun showAlert(live: LiveSpeed, settings: SpeedSettings) {
        val speed = live.speedKmh
        val visible = live.alerting && settings.enabled && speed != null
        binding.alert.root.visibility = if (visible) View.VISIBLE else View.GONE
        if (!visible) return
        val profile = settings.activeProfile
        binding.alert.alertSpeed.text = speed.toString()
        binding.alert.alertLimit.text = getString(R.string.alert_limit, profile.limitKmh, profile.name)
        binding.alert.alertQuote.text = getString(R.string.alert_quote, speedPhrases.alert(speed, profile.limitKmh))
    }

    // --- Voix ---

    private fun onWakeWordToggled(enabled: Boolean) {
        if (enabled && !MicrophonePermission.granted(this)) {
            wakeWordMicrophone.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            VeraService.setWakeWord(this, enabled)
        }
        showWakeWord(VeraState.wakeWordActive.value)
    }

    private fun showWakeWord(active: Boolean) {
        val text = when {
            !binding.wakeWord.isChecked -> null
            active -> R.string.wake_word_listening
            !MicrophonePermission.granted(this) -> R.string.wake_word_need_mic
            else -> R.string.wake_word_paused
        }
        binding.wakeStatus.visibility = if (text == null) View.GONE else View.VISIBLE
        text?.let(binding.wakeStatus::setText)
        val color = if (active) R.attr.veraPositive else R.attr.veraTextSecondary
        binding.wakeStatus.setTextColor(themeColor(color))
    }

    private fun showVoiceStatus(status: VoiceStatus) {
        binding.voiceStatus.setText(status.label())
        val color = if (status == VoiceStatus.READY) R.attr.veraPositive else R.attr.veraWarning
        binding.voiceStatus.setTextColor(themeColor(color))
        if (status == VoiceStatus.MISSING_FRENCH_VOICE) {
            binding.voiceAction.setText(R.string.voice_install)
            binding.voiceAction.setOnClickListener {
                SystemScreens.open(this, Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
            }
        } else {
            binding.voiceAction.setText(R.string.voice_settings)
            binding.voiceAction.setOnClickListener { SystemScreens.open(this, Intent(SystemScreens.TTS_SETTINGS)) }
        }
    }

    private companion object {
        const val DRIVING_CHECK_MS = 5_000L
        const val PERCENT = 100
    }
}
