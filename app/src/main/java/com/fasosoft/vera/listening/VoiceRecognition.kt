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

    /** « ouvre <nom> » pour les applis de l'autoradio (v0.17), tenu à jour par le service. */
    @Volatile
    var appPhrases: List<String> = emptyList()

    /** Vocabulaire d'une commande : les formulations connues et les noms des applis. */
    fun commandGrammar(): List<String> = grammar + appPhrases

    fun get(context: Context): SpeechInput = input ?: VoskSpeechInput(context).also { input = it }
}
