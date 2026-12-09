package com.fasosoft.vera.service

import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.voice.SpeechOutput
import com.fasosoft.vera.feature.speed.SpeedAlertMonitor
import com.fasosoft.vera.feature.speed.SpeedEstimator
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings
import com.fasosoft.vera.support.DiagnosticLog
import kotlin.math.roundToInt

/**
 * Relie le GPS, la règle d'alerte (F13) et la voix :
 * calcule la vitesse, décide quand alerter, parle en priorité urgente et publie l'état pour l'écran.
 */
class SpeedAlertController(private val speech: SpeechOutput, private val settings: () -> SpeedSettings) :
    GpsSpeedSource.Listener {
    private val phrases = SpeedPhrases.loadFrench()
    private val monitor = SpeedAlertMonitor()
    private val estimator = SpeedEstimator()

    override fun onFix(latitude: Double, longitude: Double, elapsedMillis: Long, reportedMetersPerSecond: Float?) {
        val kmh = estimator.estimate(latitude, longitude, elapsedMillis, reportedMetersPerSecond) ?: return
        val event = monitor.onSpeed(kmh, elapsedMillis, settings())
        if (event is SpeedAlertMonitor.Event.Alert) {
            if (event.first) DiagnosticLog.info(Area.VITESSE, "Alerte : ${event.speedKmh} pour ${event.limitKmh}")
            speech.speak(phrases.alert(event.speedKmh, event.limitKmh), SpeechOutput.Priority.URGENT)
        }
        VeraState.updateSpeed(LiveSpeed(GpsStatus.OK, kmh.roundToInt(), monitor.isAlerting))
    }

    /**
     * Vitesse lue par l'OBD (F25) : prend le relais seulement quand le GPS ne capte pas (ville,
     * tunnel, démarrage), avec la même règle d'alerte.
     */
    fun onObdSpeed(kmh: Int, elapsedMillis: Long) {
        val current = VeraState.speed.value
        if (current.gps == GpsStatus.OK && !current.fromObd) return
        val event = monitor.onSpeed(kmh.toDouble(), elapsedMillis, settings())
        if (event is SpeedAlertMonitor.Event.Alert) {
            speech.speak(phrases.alert(event.speedKmh, event.limitKmh), SpeechOutput.Priority.URGENT)
        }
        VeraState.updateSpeed(current.copy(speedKmh = kmh, alerting = monitor.isAlerting, fromObd = true))
    }

    override fun onSignalLost(providerEnabled: Boolean) {
        estimator.reset()
        monitor.reset()
        VeraState.updateSpeed(LiveSpeed(if (providerEnabled) GpsStatus.SEARCHING else GpsStatus.DISABLED))
    }

    /** À appeler à chaque modification des réglages ; [before] est `null` au premier appel. */
    fun onSettingsChanged(before: SpeedSettings?, after: SpeedSettings) {
        val profileChanged = before != null && before.activeProfileId != after.activeProfileId
        if (profileChanged || !after.enabled) {
            monitor.reset()
            VeraState.updateSpeed(VeraState.speed.value.copy(alerting = false))
        }
        // Nouveau profil choisi : Vera confirme la nouvelle limite
        if (profileChanged) speech.speak(phrases.profileChanged(after.activeProfile))
    }

    /** Met à jour l'état du GPS au démarrage ou après une nouvelle autorisation. */
    fun onGpsStarted(permitted: Boolean, providerEnabled: Boolean) {
        val current = VeraState.speed.value.gps
        val status = when {
            !permitted -> GpsStatus.NO_PERMISSION
            !providerEnabled -> GpsStatus.DISABLED
            current == GpsStatus.OK -> GpsStatus.OK
            else -> GpsStatus.SEARCHING
        }
        VeraState.updateSpeed(VeraState.speed.value.copy(gps = status))
    }
}
