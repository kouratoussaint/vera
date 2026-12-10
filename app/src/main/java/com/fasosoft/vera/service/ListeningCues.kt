package com.fasosoft.vera.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import com.fasosoft.vera.core.support.VeraSound

/**
 * Signaux d'une écoute de commande (v0.16) : musique en pause pendant l'écoute, signal
 * d'ouverture, signal « à toi » des tours suivants et signal de fin, sur le canal de la voix.
 */
class ListeningCues(context: Context, private val sounds: VeraSounds) {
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
        sounds.play(VeraSound.OPENING, duckMusic = false)
    }

    /** Bip standard sur le canal de la voix : teste le son sans le moteur vocal ni les fichiers de sons. */
    fun beep() {
        val tone = ToneGenerator(VeraState.audioChannel.value.stream, BEEP_VOLUME)
        tone.startTone(ToneGenerator.TONE_PROP_BEEP, BEEP_MS)
        handler.postDelayed({ tone.release() }, BEEP_MS * 2L)
    }

    /** Tour suivant d'une conversation : un signal plus court et plus doux que l'ouverture. */
    fun turn() {
        audio.requestAudioFocus(focusRequest)
        sounds.play(VeraSound.YOUR_TURN, duckMusic = false)
    }

    fun end() {
        audio.abandonAudioFocusRequest(focusRequest)
    }

    /** Conversation terminée : trois notes descendantes, une fois la musique revenue. */
    fun finish() {
        sounds.play(VeraSound.END)
    }

    private companion object {
        const val BEEP_VOLUME = 80
        const val BEEP_MS = 120
    }
}
