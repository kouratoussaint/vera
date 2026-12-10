package com.fasosoft.vera.service

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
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

    /** Signal en boucle (v0.38) : sa propre file, pour qu'un « tais-toi » ne l'arrête pas en silence. */
    private val loopHandler = Handler(Looper.getMainLooper())
    private var loopSound: VeraSound? = null
    private var loopUntil = 0L
    private val loopTick = object : Runnable {
        override fun run() {
            val sound = loopSound ?: return
            if (SystemClock.elapsedRealtime() >= loopUntil) return
            val played = sounds.play(sound, always = true)
            loopHandler.postDelayed(this, played.coerceAtLeast(MIN_BEEP_MS) + LOOP_GAP_MS)
        }
    }

    /**
     * Fait sonner [sound] en boucle, après [afterMillis] (le temps de la phrase d'alerte), jusqu'à
     * [stopLoop] ou au plus [forMillis] après l'appel.
     */
    fun startLoop(sound: VeraSound, forMillis: Long, afterMillis: Long) {
        loopHandler.removeCallbacks(loopTick)
        loopSound = sound
        loopUntil = SystemClock.elapsedRealtime() + forMillis
        loopHandler.postDelayed(loopTick, afterMillis)
    }

    fun stopLoop() {
        loopHandler.removeCallbacks(loopTick)
        loopSound = null
    }

    private companion object {
        const val GAP_MS = 60L
        const val MIN_BEEP_MS = 300L
        const val LOOP_GAP_MS = 450L
    }
}
