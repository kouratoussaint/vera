package com.fasosoft.vera.service

import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.VeraSound
import com.fasosoft.vera.core.voice.SpeechOutput
import com.fasosoft.vera.feature.speed.SpeedAlertMonitor
import com.fasosoft.vera.feature.speed.SpeedEstimator
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings
import com.fasosoft.vera.support.DiagnosticLog
import kotlin.math.roundToInt

/**
 * Relie le GPS, la règle d'alerte (F13) et la voix :
 * calcule la vitesse, décide quand alerter, parle en priorité urgente, fait sonner le signal en
 * boucle (v0.38) et publie l'état pour l'écran.
 */
class SpeedAlertController(private val signals: SignalledSpeech, private val settings: () -> SpeedSettings) :
    GpsSpeedSource.Listener {
    private val speech = signals.output(VeraSound.SPEED_ALERT) { it == SpeechOutput.Priority.URGENT }
    private val phrases = SpeedPhrases.loadFrench()
    private val monitor = SpeedAlertMonitor()
    private val estimator = SpeedEstimator()

    /** v0.55 : dépassements depuis le dernier bilan de trajet. */
    @Volatile private var alerts = 0

    /** Dépassements du trajet qui se termine ; le suivant repart de zéro. */
    fun takeAlerts(): Int = alerts.also { alerts = 0 }

    override fun onFix(latitude: Double, longitude: Double, elapsedMillis: Long, reportedMetersPerSecond: Float?) {
        val kmh = estimator.estimate(latitude, longitude, elapsedMillis, reportedMetersPerSecond) ?: return
        handle(monitor.onSpeed(kmh, elapsedMillis, settings()))
        VeraState.updateSpeed(LiveSpeed(GpsStatus.OK, kmh.roundToInt(), monitor.isAlerting))
    }

    /**
     * Vitesse lue par l'OBD (F25) : prend le relais seulement quand le GPS ne capte pas (ville,
     * tunnel, démarrage), avec la même règle d'alerte.
     */
    fun onObdSpeed(kmh: Int, elapsedMillis: Long) {
        val current = VeraState.speed.value
        if (current.gps == GpsStatus.OK && !current.fromObd) return
        handle(monitor.onSpeed(kmh.toDouble(), elapsedMillis, settings()))
        VeraState.updateSpeed(current.copy(speedKmh = kmh, alerting = monitor.isAlerting, fromObd = true))
    }

    override fun onSignalLost(providerEnabled: Boolean) {
        estimator.reset()
        monitor.reset()
        signals.stopLoop()
        VeraState.updateSpeed(LiveSpeed(if (providerEnabled) GpsStatus.SEARCHING else GpsStatus.DISABLED))
    }

    /** À appeler à chaque modification des réglages ; [before] est `null` au premier appel. */
    fun onSettingsChanged(before: SpeedSettings?, after: SpeedSettings) {
        val profileChanged = before != null && before.activeProfileId != after.activeProfileId
        if (profileChanged || !after.enabled) {
            monitor.reset()
            signals.stopLoop()
            VeraState.updateSpeed(VeraState.speed.value.copy(alerting = false))
        }
        // Nouveau profil choisi : Vera confirme la nouvelle limite
        if (profileChanged) speech.speak(phrases.profileChanged(after.activeProfile))
    }

    /**
     * Début du dépassement : signal et phrase, puis le signal en boucle ; fin de la boucle ou retour
     * sous le seuil : silence ; ensuite, un rappel (signal et phrase) à intervalle régulier.
     */
    private fun handle(event: SpeedAlertMonitor.Event?) {
        when (event) {
            is SpeedAlertMonitor.Event.Alert -> {
                if (event.first) {
                    alerts += 1
                    DiagnosticLog.info(
                        Area.VITESSE,
                        "Alerte : ${event.speedKmh} pour ${event.limitKmh}, boucle ${event.loopSeconds} s au plus",
                    )
                    signals.startLoop(VeraSound.SPEED_ALERT, event.loopSeconds * MILLIS, PHRASE_MS)
                }
                speech.speak(phrases.alert(event.speedKmh, event.limitKmh), SpeechOutput.Priority.URGENT)
            }
            SpeedAlertMonitor.Event.LoopEnded, SpeedAlertMonitor.Event.Cleared -> signals.stopLoop()
            null -> Unit
        }
    }

    /**
     * v0.44 : « Essayer le signal » : la phrase d'alerte pour la limite du profil actif dépassée de
     * 12 km/h, puis le signal en boucle pendant quelques secondes, comme en roulant.
     */
    fun tryAlert() {
        val limit = settings().activeProfile.limitKmh
        // v0.64 : l'essai apparaît au journal, pour le rapport d'essai
        DiagnosticLog.info(Area.VITESSE, "Alerte : essai du signal (limite $limit km/h)")
        signals.startLoop(VeraSound.SPEED_ALERT, TRY_LOOP_MS, PHRASE_MS)
        speech.speak(phrases.alert(limit + TRY_EXCESS_KMH, limit), SpeechOutput.Priority.URGENT)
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

    private companion object {
        const val MILLIS = 1_000L

        /** Le temps de dire « Attention, 65 pour une limite de 50 » avant que la boucle commence. */
        const val PHRASE_MS = 3_500L
        const val TRY_LOOP_MS = 7_000L
        const val TRY_EXCESS_KMH = 12
    }
}
