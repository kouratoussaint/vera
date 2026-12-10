package com.fasosoft.vera.core.nlu

import java.util.Locale
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Ce que le conducteur demande à Vera. */
enum class Intent {
    TIME,
    DATE,
    SPEED,
    PROFILE,
    FOLLOW_UP,
    ODOMETER,
    ODOMETER_SET,
    MAINTENANCE_DONE,
    FUEL,
    OBD,
    SMALL_TALK,
    THEME,
    GARAGE,
    HEALTH,
    ECO,
    REPEAT,
    STOP,
    HELP,
    GREETING,
    THANKS,

    /** Fin de la conversation (« c'est terminé ») : Vera arrête d'écouter. */
    END,

    /** Ouvrir une appli de l'autoradio par sa sorte (« ouvre la radio ») ; argument : la sorte (v0.17). */
    OPEN_APP,

    /** Piloter la musique en cours (« suivant », « pause », « qu'est-ce qui joue ») ; argument : la commande. */
    MEDIA,

    /** Carnet de trajets (v0.19) : bilan de la semaine ou du mois ; argument « semaine » ou « mois ». */
    TRIPS,

    /** Suite de conversation (« et maintenant ? », « encore ») : Vera reprend le sujet précédent. */
    FOLLOW,
    UNKNOWN,
}

/** Résultat de la compréhension : l'intention, son argument éventuel (ex. « ville ») et le texte entendu. */
data class Command(val intent: Intent, val argument: String? = null, val heard: String)

/**
 * Comprend une phrase reconnue en cherchant, après normalisation, la formulation connue
 * la plus longue qu'elle contient. Les formulations viennent de `nlu/intents_fr.json`.
 *
 * « Vera, euh, quelle heure il est ? » → [Intent.TIME].
 */
class IntentMatcher(private val catalog: IntentCatalog) {
    private data class Pattern(val words: String, val intent: Intent, val argument: String?)

    private val wakeWord = TextNormalizer.normalize(catalog.motDeReveil)
    private val patterns = catalog.intentions
        .flatMap { def -> def.phrases.map { Pattern(TextNormalizer.normalize(it), def.intention, def.argument) } }
        .sortedByDescending { it.words.length }

    fun match(heard: String): Command {
        val text = " ${withoutWakeWord(TextNormalizer.normalize(heard))} "
        val found = patterns.firstOrNull { text.contains(" ${it.words} ") }
        return Command(found?.intent ?: Intent.UNKNOWN, found?.argument, heard)
    }

    /**
     * Toutes les formulations connues, pour restreindre la reconnaissance vocale à ce vocabulaire
     * (bien plus fiable avec un petit modèle hors ligne).
     */
    fun grammar(): List<String> = (
        catalog.intentions.flatMap { it.phrases } + catalog.motDeReveil +
            FrenchNumbers.vocabulary
        )
        .map { it.lowercase(Locale.FRENCH) }
        .distinct()

    private fun withoutWakeWord(text: String): String = text.split(' ').filterNot { it == wakeWord }.joinToString(" ")

    companion object {
        private const val FRENCH_RESOURCE = "/nlu/intents_fr.json"

        fun loadFrench(): IntentMatcher {
            val stream = checkNotNull(IntentMatcher::class.java.getResourceAsStream(FRENCH_RESOURCE)) {
                "Ressource introuvable : $FRENCH_RESOURCE"
            }
            val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return IntentMatcher(Json.decodeFromString(IntentCatalog.serializer(), text))
        }
    }
}

@Serializable
data class IntentCatalog(val motDeReveil: String, val intentions: List<IntentDefinition>)

@Serializable
data class IntentDefinition(
    @SerialName("intention") val intention: Intent,
    val argument: String? = null,
    val phrases: List<String>,
)
