package com.fasosoft.vera.service

import com.fasosoft.vera.core.voice.SpeechOutput

/** Garde en mémoire la dernière phrase dite, pour la commande « répète ». */
class RememberingSpeech(private val delegate: SpeechOutput) : SpeechOutput {
    var lastSpoken: String? = null
        private set

    override fun speak(text: String, priority: SpeechOutput.Priority) {
        lastSpoken = text
        delegate.speak(text, priority)
    }

    override fun stop() = delegate.stop()
}
