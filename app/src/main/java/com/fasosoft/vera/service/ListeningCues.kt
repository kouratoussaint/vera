package com.fasosoft.vera.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper

/** Signaux d'une écoute de commande : musique en pause pendant l'écoute et bip de départ, sur le canal de la voix. */
class ListeningCues(context: Context) {
    private val audio = context.applicationContext.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())

    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        .build()

    fun begin() {
        audio.requestAudioFocus(focusRequest)
        beep()
    }

    /** Bip sur le canal de la voix : permet aussi de tester le son sans le moteur vocal. */
    fun beep() {
        val tone = ToneGenerator(VeraState.audioChannel.value.stream, BEEP_VOLUME)
        tone.startTone(ToneGenerator.TONE_PROP_BEEP, BEEP_MS)
        handler.postDelayed({ tone.release() }, BEEP_MS * 2L)
    }

    /** Tour suivant d'une conversation : un signal plus court et plus doux que l'ouverture. */
    fun turn() {
        audio.requestAudioFocus(focusRequest)
        val tone = ToneGenerator(VeraState.audioChannel.value.stream, TURN_VOLUME)
        tone.startTone(ToneGenerator.TONE_PROP_BEEP, TURN_MS)
        handler.postDelayed({ tone.release() }, TURN_MS * 2L)
    }

    fun end() {
        audio.abandonAudioFocusRequest(focusRequest)
    }

    private companion object {
        const val BEEP_VOLUME = 80
        const val BEEP_MS = 120
        const val TURN_VOLUME = 45
        const val TURN_MS = 70
    }
}
