package com.fasosoft.vera.service

import android.content.Context
import android.os.SystemClock
import com.fasosoft.vera.core.support.SoundPolicy
import com.fasosoft.vera.core.support.VeraSound
import com.fasosoft.vera.core.voice.SpeechOutput
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.feature.assistant.pro.EcoDriving
import com.fasosoft.vera.feature.assistant.pro.EcoSummary
import com.fasosoft.vera.feature.assistant.pro.ProSpeech
import com.fasosoft.vera.feature.assistant.trip.TalkSpeech
import com.fasosoft.vera.feature.assistant.trip.TripCompanion
import com.fasosoft.vera.feature.assistant.trip.TripReport
import com.fasosoft.vera.feature.followup.TrackRecorder
import com.fasosoft.vera.feature.followup.TripEntry
import com.fasosoft.vera.feature.obd.ObdSpeech
import com.fasosoft.vera.feature.speed.SpeedSettings
import com.fasosoft.vera.trips.TripReportActivity
import com.fasosoft.vera.ui.DayNight
import com.fasosoft.vera.vehicle.Garages
import java.time.LocalDateTime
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

    /** v0.62 : positions du trajet en cours, selon Réglages › Conduite › Positions des trajets. */
    private val track = TrackRecorder()
    private val places = { VeraPreferences(context).tripPlaces }
    private val gps = GpsSpeedSource(
        context,
        OdometerTracker(VeraState.followUp, trip, eco, speedAlerts, TrackFeed(track, places)),
    )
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

    /** v0.29 : contact coupé, le trajet en cours va au carnet sans attendre ; v0.55 : sans bilan. */
    fun endTripNow() {
        endTripNow(trip, track.take(places()))
        eco.take()
        speedAlerts.takeAlerts()
    }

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
        // v0.19 : carnet de trajets ; v0.55 : gestes et alertes du trajet, pour son bilan
        val ended = trip.takeEnded()
        val ecoSummary = ended?.let { eco.take() }
        val alerts = ended?.let { speedAlerts.takeAlerts() } ?: 0
        // v0.60 : la note du bilan est gardée au carnet avec le trajet (trajets avec bilan seulement)
        val score = ecoSummary?.takeIf { event is TripCompanion.Event.Arrived }?.let {
            TripReport(LocalDateTime.now(), 0.0, 0, speedAlerts = alerts, eco = it).score
        }
        val entry = ended?.let { recordTrip(it, before, score, track.take(places())) }
        when (event) {
            // v0.58 : la pause se coupe dans Annonces de Vera
            is TripCompanion.Event.Break -> if (VeraPreferences(context).breakReminder) {
                signals.say(VeraSound.REMINDER, talk.event(event, Garages.firstName))
            }
            is TripCompanion.Event.Arrived -> arrived(event, entry, ecoSummary ?: EcoSummary(), alerts)
            null -> Unit
        }
    }

    /** F23 : conseil d'éco-conduite à l'arrivée ; v0.55 : note dite, et bilan à l'écran. */
    private fun arrived(event: TripCompanion.Event.Arrived, entry: TripEntry?, summary: EcoSummary, alerts: Int) {
        val report = TripReport(
            endedAt = LocalDateTime.now(),
            km = entry?.km ?: event.km.toDouble(),
            minutes = event.minutes,
            liters = entry?.liters,
            amount = entry?.amount,
            speedAlerts = alerts,
            eco = summary,
        )
        VeraState.lastTripState.value = report
        voice.speak(
            listOf(talk.event(event, Garages.firstName), pro.ecoTip(summary), talk.score(report)).joinToString(" "),
        )
        TripReportActivity.showAtArrival(context)
    }

    private companion object {
        const val TRIP_TICK_MS = 15_000L
    }
}
