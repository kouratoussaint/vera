package com.fasosoft.vera.feature.assistant.wake

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Interruption à la voix (v0.42, essai) : pendant que Vera parle, « stop », « tais-toi », « chut » ou « silence »
 * la font taire. Les mots doivent être reconnus avec une confiance d'au moins [MIN_CONFIDENCE], pour
 * que la voix de Vera elle-même ne l'interrompe pas.
 */
object BargeIn {
    val keywords = setOf("stop", "chut", "tais-toi", "tais", "silence")

    /** Mots proches, pour absorber la voix de Vera et les bruits de la route. */
    private val absorbers = listOf("vera", "oui", "non", "on", "il", "elle", "tu", "je", "la", "le", "de", "et", "ça")

    val grammar: List<String> = keywords.toList() + absorbers

    const val MIN_CONFIDENCE = 0.7

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class Word(val word: String, val conf: Double = 0.0)

    @Serializable
    private data class Result(val result: List<Word> = emptyList())

    /** Vrai si le résultat JSON de la reconnaissance contient un mot d'arrêt assez sûr. */
    fun detectedIn(resultJson: String?): Boolean {
        val result = runCatching { json.decodeFromString(Result.serializer(), resultJson.orEmpty()) }.getOrNull()
        return result?.result.orEmpty().any { it.word in keywords && it.conf >= MIN_CONFIDENCE }
    }
}
