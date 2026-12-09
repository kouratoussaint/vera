package com.fasosoft.vera.feature.assistant.wake

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Mot de réveil « Vera » (F07), repéré par la reconnaissance vocale hors ligne.
 *
 * La grammaire contient aussi des mots qui sonnent pareil (« verra », « verre »…) : ils absorbent
 * ces sons, ce qui évite de prendre « on verra » pour un appel à Vera.
 */
object WakeWord {
    const val KEYWORD = "vera"

    /** Confiance minimale du mot reconnu ; plus haute = moins de faux réveils, plus de « Vera » manqués. */
    const val MIN_CONFIDENCE = 0.6

    private val decoys = listOf("verra", "verre", "vers", "vrai", "très")

    val grammar: List<String> = listOf(KEYWORD) + decoys

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class Word(val word: String, val conf: Double = 0.0)

    @Serializable
    private data class Result(val result: List<Word> = emptyList())

    /**
     * Vrai si le résultat JSON de la reconnaissance (avec le détail des mots) contient « vera »
     * avec une confiance suffisante.
     */
    fun detectedIn(resultJson: String?, minConfidence: Double = MIN_CONFIDENCE): Boolean {
        val result = runCatching { json.decodeFromString(Result.serializer(), resultJson.orEmpty()) }.getOrNull()
        return result?.result.orEmpty().any { it.word == KEYWORD && it.conf >= minConfidence }
    }
}

/** Décide si le micro doit écouter le mot de réveil en ce moment. */
object WakeWordPolicy {
    /**
     * @param enabled le conducteur a activé le mot de réveil
     * @param microphoneAvailable le micro est autorisé et utilisable par le service
     * @param speaking Vera parle (on n'écoute pas, pour qu'elle ne se réveille pas toute seule)
     * @param inCommand une commande est déjà en cours d'écoute
     */
    fun shouldListen(enabled: Boolean, microphoneAvailable: Boolean, speaking: Boolean, inCommand: Boolean): Boolean =
        enabled && microphoneAvailable && !speaking && !inCommand
}
