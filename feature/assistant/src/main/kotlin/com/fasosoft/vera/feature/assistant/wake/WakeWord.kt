package com.fasosoft.vera.feature.assistant.wake

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Sensibilité du mot de réveil : plus haute = moins de « Vera » manqués, plus de faux réveils.
 * Les seuils sont la confiance minimale du mot reconnu (ADR 0005).
 */
@Suppress("MagicNumber")
enum class WakeSensitivity(val minConfidence: Double) {
    LOW(0.7),
    NORMAL(0.55),
    HIGH(0.45),
    ;

    companion object {
        val DEFAULT = NORMAL

        fun fromName(name: String?): WakeSensitivity = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/**
 * Mot de réveil « Vera » ou « Véra » (F07), repéré par la reconnaissance vocale hors ligne (ADR 0005).
 *
 * Pour le petit modèle français, « Véra » se prononce comme « verra » : les deux comptent, mais
 * seulement s'ils ouvrent la phrase (après « hé » au plus). « On verra », « il verra » ou « tu
 * verras » commencent par un autre mot et ne réveillent pas Vera. La grammaire contient ces mots
 * d'amorce et d'autres mots proches (« verre », « vrai »…) pour absorber ces sons.
 */
object WakeWord {
    /** Mots qui réveillent Vera : « vera » et son homophone « verra » (« Véra »). */
    val keywords = setOf("vera", "verra")

    private val prefixes = setOf("hé", "eh")

    private val absorbers = listOf(
        "on", "il", "elle", "tu", "je", "nous", "bon", "ça", "dis",
        "verre", "vers", "vrai", "très", "voilà", "bravo",
    )

    val grammar: List<String> = keywords.toList() + prefixes + absorbers

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class Word(val word: String, val conf: Double = 0.0)

    @Serializable
    private data class Result(val result: List<Word> = emptyList())

    /**
     * Vrai si le résultat JSON de la reconnaissance (avec le détail des mots) commence par « vera »
     * ou « verra », après « hé » au plus, avec une confiance d'au moins [minConfidence].
     */
    fun detectedIn(resultJson: String?, minConfidence: Double = WakeSensitivity.DEFAULT.minConfidence): Boolean {
        val result = runCatching { json.decodeFromString(Result.serializer(), resultJson.orEmpty()) }.getOrNull()
        val first = result?.result.orEmpty().firstOrNull { it.word !in prefixes } ?: return false
        return first.word in keywords && first.conf >= minConfidence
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
