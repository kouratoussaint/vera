package com.fasosoft.vera.core.voice

import android.media.AudioRecord
import android.media.audiofx.AcousticEchoCanceler
import org.vosk.android.SpeechService

/**
 * Annulation d'écho (v0.42, essai d'interruption à la voix) : pendant que Vera parle, le micro de
 * Vosk entend aussi sa voix ; l'annulation d'écho d'Android la retire si l'appareil la propose.
 * Vosk ne donne pas son micro : on le lit dans le champ `recorder` de [SpeechService].
 */
internal object EchoCanceller {
    val available: Boolean get() = runCatching { AcousticEchoCanceler.isAvailable() }.getOrDefault(false)

    /** Active l'annulation d'écho sur le micro de [service] ; null si l'appareil ne la propose pas. */
    fun attach(service: SpeechService): AcousticEchoCanceler? = runCatching {
        val field = SpeechService::class.java.getDeclaredField("recorder").apply { isAccessible = true }
        val recorder = field.get(service) as AudioRecord
        AcousticEchoCanceler.create(recorder.audioSessionId)?.apply { enabled = true }
    }.getOrNull()
}
