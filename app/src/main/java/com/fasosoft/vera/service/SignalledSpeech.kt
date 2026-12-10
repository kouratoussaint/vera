package com.fasosoft.vera.service

import android.os.Handler
import android.os.Looper
import com.fasosoft.vera.core.support.VeraSound
import com.fasosoft.vera.core.voice.SpeechOutput

/** Un signal de Vera, puis la phrase une fois le signal joué : rappel, alerte, problème du véhicule. */
class SignalledSpeech(private val voice: SpeechOutput, private val sounds: VeraSounds) {
    private val handler = Handler(Looper.getMainLooper())

    fun say(sound: VeraSound, text: String, priority: SpeechOutput.Priority = SpeechOutput.Priority.NORMAL) {
        val wait = sounds.play(sound)
        if (wait == 0L) {
            voice.speak(text, priority)
        } else {
            handler.postDelayed({ voice.speak(text, priority) }, wait + GAP_MS)
        }
    }

    /** Sortie vocale qui fait précéder de [sound] les phrases retenues par [signalled]. */
    fun output(sound: VeraSound, signalled: (SpeechOutput.Priority) -> Boolean = { true }): SpeechOutput =
        object : SpeechOutput {
            override fun speak(text: String, priority: SpeechOutput.Priority) {
                if (signalled(priority)) say(sound, text, priority) else voice.speak(text, priority)
            }

            override fun stop() {
                handler.removeCallbacksAndMessages(null)
                voice.stop()
            }
        }

    private companion object {
        const val GAP_MS = 60L
    }
}
