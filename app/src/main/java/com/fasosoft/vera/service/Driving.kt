package com.fasosoft.vera.service

import android.content.Context
import android.os.SystemClock
import com.fasosoft.vera.core.support.SoundPolicy
import com.fasosoft.vera.core.support.VeraSound
import com.fasosoft.vera.core.voice.SpeechOutput
import com.fasosoft.vera.feature.assistant.pro.EcoDriving
import com.fasosoft.vera.feature.assistant.pro.ProSpeech
import com.fasosoft.vera.feature.assistant.trip.TalkSpeech
import com.fasosoft.vera.feature.assistant.trip.TripCompanion
import com.fasosoft.vera.feature.obd.ObdSpeech
import com.fasosoft.vera.feature.speed.SpeedSettings
import com.fasosoft.vera.ui.DayNight
import com.fasosoft.vera.vehicle.Garages
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * La conduite (v0.41, sortie de [VeraService]) : vitesse GPS et alerte (F13), compteur estimé
 * ([OdometerTracker]), moteur par le boîtier OBD-II (F11) et carburant bas, compagnon de route et
 * carnet de trajets (F12, v0.19), éco-conduite (F23), jour et nuit (F28).
 */
class Driving(
    private val context: Context,
    private val scope: CoroutineScope,
    private val voice: SpeechOutput,
    private val signals: SignalledSpeech,
) {
    val trip = TripCompanion()
    val eco = EcoDriving()
    private val pro by lazy { ProSpeech.french() }
    private val talk by lazy { TalkSpeech.french() }
    private val speedAlerts = SpeedAlertController(signals) { VeraState.speedSettings.value }
    private val gps = GpsSpeedSource(context, OdometerTracker(VeraState.followUp, trip, eco, speedAlerts))
    private val obdSpeech = ObdSpeech.french()
    private val fuelAlerts = FuelAlerts(signals, obdSpeech)
    val obd = ObdMonitor(context, scope, obdSpeech, voice, signals.output(VeraSound.VEHICLE_PROBLEM)) { readings ->
        readings.speedKmh?.let { speedAlerts.onObdSpeed(it, SystemClock.elapsedRealtime()) }
        eco.onRpm(readings.rpm)
        // v0.17 : carburant bas
        fuelAlerts.onLevel(readings.fuelLevelPercent)
    }

    /** Compagnon de route et suivi des réglages de vitesse ; une fois, à la création du service. */
    fun start() {
        scope.launch { tripLoop() }
        scope.launch {
            var previous: SpeedSettings? = null
            VeraState.speedSettings.collect { settings ->
                speedAlerts.onSettingsChanged(previous, settings)
                previous = settings
            }
        }
    }

    /** GPS (une autorisation a pu être accordée entre-temps) et boîtier OBD selon les réglages. */
    fun refresh(obdEnabled: Boolean, obdTarget: ObdTarget?) {
        speedAlerts.onGpsStarted(gps.start(), gps.isProviderEnabled())
        obd.configure(obdEnabled, obdTarget)
    }

    /** v0.44 : « Essayer le signal » de l'écran Vitesse. */
    fun tryAlert() = speedAlerts.tryAlert()

    /** v0.29 : contact coupé, le trajet en cours va au carnet sans attendre. */
    fun endTripNow() = endTripNow(trip)

    fun stop() {
        gps.stop()
        obd.stop()
    }

    /** F12 : propose une pause après deux heures de route et salue la fin du trajet ; F28 : jour et nuit. */
    private suspend fun tripLoop() {
        while (true) {
            delay(TRIP_TICK_MS)
            // F28 : passage au thème de jour ou de nuit au lever et au coucher du soleil
            DayNight.refresh(context)
            tick(SystemClock.elapsedRealtime())
        }
    }

    private fun tick(now: Long) {
        val speed = VeraState.speed.value.speedKmh?.toDouble()
        val event = trip.onTick(now, speed, SoundPolicy.isNight(LocalTime.now().hour))
        val before = VeraState.tripState.value
        VeraState.tripState.value = trip.progress(now)?.let { TripState(it.minutes, it.km, obd.tripLitersSoFar) }
        // v0.19 : carnet de trajets
        trip.takeEnded()?.let { recordTrip(it, before) }
        event?.let { ended ->
            // F23 : conseil d'éco-conduite à l'arrivée
            val tip = (ended as? TripCompanion.Event.Arrived)?.let { pro.ecoTip(eco.take()) }
            val text = listOfNotNull(talk.event(ended, Garages.firstName), tip).joinToString(" ")
            if (ended is TripCompanion.Event.Break) signals.say(VeraSound.REMINDER, text) else voice.speak(text)
        }
    }

    private companion object {
        const val TRIP_TICK_MS = 15_000L
    }
}
