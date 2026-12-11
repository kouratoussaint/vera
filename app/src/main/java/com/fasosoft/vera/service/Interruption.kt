package com.fasosoft.vera.service

import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.voice.SpeechInput
import com.fasosoft.vera.feature.assistant.wake.BargeIn
import com.fasosoft.vera.support.DiagnosticLog

/**
 * Interruption à la voix (v0.42, essai, désactivée par défaut) : pendant que Vera parle, le micro
 * n'écoute que « stop », « tais-toi », « chut » ou « silence » ([BargeIn]), avec l'annulation d'écho
 * d'Android pour ne pas entendre Vera elle-même. Rien n'est enregistré.
 */
internal class Interruption(private val input: SpeechInput, private val onInterrupt: () -> Unit) {
    var active = false
        private set
    private var announced = false

    /** Écoute tant que [stillSpeaking] reste vrai. */
    fun start(stillSpeaking: () -> Boolean) {
        if (active) return
        active = true
        input.prepare { ready ->
            when {
                !active -> Unit
                !ready || !stillSpeaking() -> active = false
                else -> listen()
            }
        }
    }

    fun stop() {
        if (!active) return
        active = false
        input.cancel()
    }

    private fun listen() {
        if (!announced) {
            announced = true
            val echo = if (input.echoCancellation) "disponible" else "absente sur cet appareil"
            DiagnosticLog.info(Area.VOIX, "Interruption à la voix : annulation d'écho $echo")
        }
        input.listenForKeyword(
            BargeIn.grammar,
            BargeIn::detectedIn,
            onDetected = {
                active = false
                DiagnosticLog.info(Area.VOIX, "Voix : interrompue à la voix")
                onInterrupt()
            },
            onError = { active = false },
            echoCancel = true,
        )
    }
}
