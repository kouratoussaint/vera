package com.fasosoft.vera.service

import android.content.Context
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.SoundPolicy
import com.fasosoft.vera.core.support.VoiceTuning
import com.fasosoft.vera.core.voice.AndroidTtsSpeechOutput
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.support.DiagnosticLog
import java.time.LocalTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Réglages de la voix et des sons (v0.16), partagés entre l'écran « Son et mot de réveil » et le service. */
object VoiceTuningState {
    private val state = MutableStateFlow(VoiceTuning())
    private val installed = MutableStateFlow<List<String>>(emptyList())
    private var preferences: VeraPreferences? = null

    val current: StateFlow<VoiceTuning> = state.asStateFlow()

    /** Voix françaises hors ligne du moteur vocal, connues une fois le moteur prêt. */
    val voices: StateFlow<List<String>> = installed.asStateFlow()

    fun init(context: Context) {
        if (preferences != null) return
        val prefs = VeraPreferences(context)
        preferences = prefs
        state.value = prefs.voiceTuning
    }

    fun update(transform: (VoiceTuning) -> VoiceTuning) {
        val next = transform(state.value)
        if (next == state.value) return
        state.value = next
        preferences?.voiceTuning = next
    }

    fun publishVoices(names: List<String>) {
        installed.value = names
    }
}

/** Relie la voix aux états partagés (v0.16) : parole (orbe, conversation), mots prononcés, volume de nuit. */
internal fun AndroidTtsSpeechOutput.connect(onSpeaking: (Boolean) -> Unit) {
    speakingListener = { speaking ->
        ConversationState.speaking(speaking)
        onSpeaking(speaking)
    }
    wordListener = ConversationState::pulse
    // v0.40 : une phrase sans fin signalée ; à la deuxième, le moteur de synthèse est relancé
    stallListener = { stalls ->
        DiagnosticLog.warn(
            Area.VOIX,
            "Voix : phrase sans fin signalée ($stalls de suite)" + if (stalls >= 2) ", moteur relancé" else "",
        )
    }
    // v0.82.1 : moteur arrêté par Android (souvent pendant la veille) : relancé, la phrase repart
    refusedListener = { refusals ->
        DiagnosticLog.warn(
            Area.VOIX,
            if (refusals > 2) {
                "Voix : phrase refusée $refusals fois de suite par le moteur, abandonnée"
            } else {
                "Voix : moteur de synthèse déconnecté, relancé ; la phrase sera dite"
            },
        )
    }
    // v0.76 : phrase commencée dont la fin n'est pas signalée : la parole est libérée, sans relance
    endMissedListener =
        { DiagnosticLog.info(Area.VOIX, "Voix : fin de phrase non signalée, parole libérée sans relance") }
    volumeProvider = { SoundPolicy.voiceVolume(LocalTime.now().hour, VoiceTuningState.current.value.nightSoft) }
}

/**
 * v0.79.1 : voix plus forte que la musique par un gain sur la voix seule (environ 5 crans de
 * l'autoradio), sans changer le volume : la barre de volume ne s'affiche plus quand Vera parle.
 */
internal fun AndroidTtsSpeechOutput.boostVoice(enabled: () -> Boolean) {
    gainProvider = { if (enabled()) VOICE_GAIN_MB else 0 }
    gainRefusedListener = {
        DiagnosticLog.warn(Area.VOIX, "Voix : amplification refusée par l'appareil, voix au volume normal")
    }
}

private const val VOICE_GAIN_MB = 800

/** Vitesse de parole et voix choisies par le conducteur. */
internal fun AndroidTtsSpeechOutput.tune(tuning: VoiceTuning) {
    speechRate = tuning.rate
    preferredVoice = tuning.voiceName
}
