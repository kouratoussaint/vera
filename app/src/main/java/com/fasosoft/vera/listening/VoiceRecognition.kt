package com.fasosoft.vera.listening

import android.content.Context
import com.fasosoft.vera.core.nlu.IntentMatcher
import com.fasosoft.vera.core.voice.SpeechInput
import com.fasosoft.vera.core.voice.VoskSpeechInput

/** Une seule reconnaissance vocale pour toute l'appli : le modèle n'est chargé qu'une fois. */
object VoiceRecognition {
    private var input: SpeechInput? = null

    /** Formulations connues, pour restreindre la reconnaissance (voir `nlu/intents_fr.json`). */
    val grammar: List<String> by lazy { IntentMatcher.loadFrench().grammar() }

    fun get(context: Context): SpeechInput = input ?: VoskSpeechInput(context).also { input = it }
}
