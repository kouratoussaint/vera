package com.fasosoft.vera.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper

/** Signaux d'une écoute de commande : musique en pause pendant l'écoute et bip de départ. */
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
        val tone = ToneGenerator(AudioManager.STREAM_MUSIC, BEEP_VOLUME)
        tone.startTone(ToneGenerator.TONE_PROP_BEEP, BEEP_MS)
        handler.postDelayed({ tone.release() }, BEEP_MS * 2L)
    }

    fun end() {
        audio.abandonAudioFocusRequest(focusRequest)
    }

    private companion object {
        const val BEEP_VOLUME = 60
        const val BEEP_MS = 120
    }
}
