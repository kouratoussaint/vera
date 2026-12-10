package com.fasosoft.vera.listening

import android.content.Context
import com.fasosoft.vera.core.nlu.IntentMatcher
import com.fasosoft.vera.core.voice.SpeechInput
import com.fasosoft.vera.core.voice.VoskSpeechInput
import com.fasosoft.vera.feature.assistant.DayCommands
import com.fasosoft.vera.feature.assistant.NavigationCommands

/** Une seule reconnaissance vocale pour toute l'appli : le modèle n'est chargé qu'une fois. */
object VoiceRecognition {
    private var input: SpeechInput? = null

    /** Formulations connues, pour restreindre la reconnaissance (voir `nlu/intents_fr.json`). */
    val grammar: List<String> by lazy {
        // v0.34 : villes et lieux pour « emmène-moi à … »
        // v0.35 : noms des fêtes et opérations de calcul
        (
            IntentMatcher.loadFrench().grammar() + NavigationCommands.vocabulary() + DayCommands.vocabulary()
            ).distinct()
    }

    /** « ouvre <nom> » pour les applis de l'autoradio (v0.17), tenu à jour par le service. */
    @Volatile
    var appPhrases: List<String> = emptyList()

    /** « appelle <nom> » pour les contacts du téléphone relié (v0.34), en mémoire seulement. */
    @Volatile
    var contactPhrases: List<String> = emptyList()

    /** Vocabulaire d'une commande : les formulations connues, les noms des applis et des contacts. */
    fun commandGrammar(): List<String> = grammar + appPhrases + contactPhrases

    fun get(context: Context): SpeechInput = input ?: VoskSpeechInput(context).also { input = it }
}
