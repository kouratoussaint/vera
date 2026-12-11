package com.fasosoft.vera.service

import android.os.SystemClock
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.voice.VoiceStatus
import com.fasosoft.vera.support.DiagnosticLog
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Démarrage du service (v0.24) : Vera doit parler vite quand l'autoradio s'allume.
 *
 * - le mot de réveil (chargement du modèle Vosk, lourd pour le processeur) n'est lancé qu'après
 *   la salutation, ou au plus tard [WAKE_DEFER_MAX_MS] après le lancement ;
 * - chaque étape est notée au journal, avec le temps écoulé depuis l'allumage de l'appareil et
 *   depuis le lancement du service, pour mesurer sur l'autoradio.
 */
internal class Startup(private val scope: CoroutineScope, private val onWakeAllowed: () -> Unit) {
    private val launchedAt = SystemClock.elapsedRealtime()

    /** Faux tant que la salutation de démarrage n'est pas finie. */
    var wakeAllowed = false
        private set

    fun begin() {
        log("service lancé")
        scope.launch {
            val status = VeraState.voice.first { it != VoiceStatus.STARTING }
            log("voix ${if (status == VoiceStatus.READY) "prête" else "indisponible ($status)"}")
        }
        scope.launch {
            ConversationState.speaking.first { it }
            log("Vera parle")
        }
        // v0.40 : la vitesse et l'alerte n'attendent pas la voix ; on mesure quand le GPS capte
        scope.launch {
            VeraState.speed.first { it.gps == GpsStatus.OK }
            log("GPS capté, alerte de vitesse active")
        }
        scope.launch {
            withTimeoutOrNull(WAKE_DEFER_MAX_MS) {
                VeraState.voice.first { it != VoiceStatus.STARTING }
                // Laisse la salutation commencer, puis attend qu'elle soit dite
                delay(GREETING_START_MS)
                ConversationState.speaking.first { !it }
            }
            wakeAllowed = true
            log("mot de réveil autorisé")
            onWakeAllowed()
        }
    }

    private fun log(step: String) {
        val now = SystemClock.elapsedRealtime()
        DiagnosticLog.info(
            Area.APP,
            "Démarrage : $step, ${seconds(now - launchedAt)} s après le lancement " +
                "(${seconds(now)} s après l'allumage)",
        )
    }

    private fun seconds(ms: Long) = String.format(Locale.FRENCH, "%.1f", ms / MS_PER_SECOND)

    private companion object {
        const val WAKE_DEFER_MAX_MS = 20_000L
        const val GREETING_START_MS = 1_500L
        const val MS_PER_SECOND = 1_000.0
    }
}
