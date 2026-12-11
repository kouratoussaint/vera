package com.fasosoft.vera.ui.home

import android.content.Context
import android.view.View
import com.fasosoft.vera.R
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.LayoutClockBinding
import com.fasosoft.vera.databinding.LayoutDrivingBinding
import com.fasosoft.vera.databinding.LayoutSpeedAlertBinding
import com.fasosoft.vera.feature.greeting.GreetingBuilder
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings
import com.fasosoft.vera.service.ConversationState
import com.fasosoft.vera.service.ListeningState
import com.fasosoft.vera.service.LiveSpeed
import com.fasosoft.vera.service.LocationPermissions
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.ClockScreen
import com.fasosoft.vera.ui.DrivingScreen
import com.fasosoft.vera.ui.Motion
import com.fasosoft.vera.ui.views.OrbState
import com.fasosoft.vera.vehicle.Garages
import com.fasosoft.vera.vehicle.VehicleState
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

/** État réel de l'accueil, le même pour l'accueil de l'appli et celui du lanceur. */
fun homeUi(context: Context, preferences: VeraPreferences): HomeUi {
    val live = VeraState.speed.value
    val settings = VeraState.speedSettings.value
    return HomeUi(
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
        backgroundLocation = LocationPermissions.hasBackground(context),
        orb = orbState(VeraState.listening.value, ConversationState.speaking.value),
    )
}

/** État de l'orbe (v0.16) : Vera parle, t'écoute, réfléchit à ce qu'elle a entendu, ou attend. */
fun orbState(listening: ListeningState, speaking: Boolean): OrbState = when {
    speaking -> OrbState.SPEAKING
    listening is ListeningState.Listening || listening == ListeningState.Preparing -> OrbState.LISTENING
    listening is ListeningState.Heard -> OrbState.THINKING
    else -> OrbState.IDLE
}

/** Tout changement qui redessine l'accueil. */
fun homeChanges(): Flow<Unit> = merge(
    VeraState.speed.map { },
    VeraState.speedSettings.map { },
    VeraState.obd.map { },
    VeraState.trip.map { },
    VeraState.lastTrip.map { },
    VeraState.followUp.snapshot.map { },
    VeraState.voice.map { },
    VeraState.listening.map { },
    ConversationState.speaking.map { },
    Garages.garage.map { },
    VehicleState.vehicle.map { },
)

/**
 * Par-dessus l'accueil : écran de conduite (F27), écran de veille (F31) et alerte de vitesse.
 * Partagé par l'accueil de l'appli et celui du lanceur.
 */
class HomeOverlays(root: View, greetings: GreetingBuilder, onTalk: () -> Unit) {
    private val driving = DrivingScreen(LayoutDrivingBinding.bind(root.findViewById(R.id.driving)), onTalk)
    private val clock = ClockScreen(LayoutClockBinding.bind(root.findViewById(R.id.clock)), greetings)
    private val alert = LayoutSpeedAlertBinding.bind(root.findViewById(R.id.alert))
    private val phrases by lazy { SpeedPhrases.loadFrench() }
    private val context = root.context

    init {
        alert.alertChangeProfile.setOnClickListener { VeraState.updateSpeedSettings(SpeedSettings::withNextProfile) }
    }

    fun touched() = clock.touched()

    fun render(preferences: VeraPreferences) {
        val live = VeraState.speed.value
        val settings = VeraState.speedSettings.value
        val shown = driving.render(live, settings, preferences.drivingMode)
        clock.render(preferences.screenSaver, live.speedKmh, shown)
        showAlert(live, settings)
    }

    private fun showAlert(live: LiveSpeed, settings: SpeedSettings) {
        val speed = live.speedKmh
        val visible = live.alerting && settings.enabled && speed != null
        Motion.alert(alert.root, visible)
        if (!visible) return
        val profile = settings.activeProfile
        alert.alertSpeed.text = speed.toString()
        alert.alertLimit.text = context.getString(R.string.alert_limit, profile.limitKmh, profile.name)
        alert.alertQuote.text = context.getString(R.string.alert_quote, phrases.alert(speed, profile.limitKmh))
    }
}
