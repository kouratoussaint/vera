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

    /** v0.27 : échéance administrative (assurance, visite technique) ; argument = son identifiant. */
    DEADLINE,

    /** v0.27 : prochain entretien d'une pièce ; argument = identifiant de l'entretien. */
    TASK,

    /** v0.27 : ouvrir un écran de Vera ; argument = identifiant de l'écran. */
    SCREEN,

    /** v0.27 : régler Vera à la voix (jour, nuit, sons, vitesse de parole, texte, mode conduite). */
    SETTING,

    /** v0.27 : bilans (autonomie, dernier trajet, trajets du jour, échéances du mois). */
    REVIEW,

    /** v0.28 : noter la date d'une échéance (« mon assurance expire le 31 mars ») ; argument = son identifiant. */
    DEADLINE_SET,

    /** v0.28 : noter un plein (« j'ai fait le plein de 40 litres pour 30 000 francs »). */
    FUEL_ADD,

    /** v0.29 : marquer le dernier trajet pro ou perso ; argument « pro » ou « perso ». */
    TRIP_PURPOSE,

    /** v0.30 : envoyer par Bluetooth ; argument « rapport », « carnet » ou « sauvegarde ». */
    SHARE,

    /**
     * v0.33 : régler l'autoradio (son, radio, source, luminosité, Wi-Fi, Bluetooth) ; argument = le
     * réglage (« volume-plus », « radio-frequence »…), la valeur éventuelle est lue dans la phrase.
     */
    DEVICE,

    /**
     * v0.34 : téléphone en Bluetooth (« appelle Moussa », « compose le 70 12 34 56 », « décroche ») ;
     * argument = l'action, le nom ou le numéro sont lus dans la phrase.
     */
    PHONE,

    /** v0.34 : itinéraire (« emmène-moi à Bobo-Dioulasso ») ou service proche ; argument = le service. */
    NAVIGATE,

    /**
     * v0.35 : infos du jour ; argument « ferie », « ferie-aujourdhui », « compte » (dans combien de
     * jours), « jour-de » (quel jour tombe…), « semaine » ou « calcul ».
     */
    DAY,

    /** v0.42 : réponse « oui » à une question de Vera (confirmation, choix). */
    YES,

    /** v0.42 : réponse « non » à une question de Vera. */
    NO,

    /** v0.42 : « annule » : défaire la dernière action dans les 10 secondes. */
    UNDO,

    /** v0.42 : « le premier », « le deuxième » : choix parmi deux propositions ; argument « 1 » ou « 2 ». */
    CHOICE,
    UNKNOWN,
}

/**
 * Résultat de la compréhension : l'intention, son argument éventuel (ex. « ville ») et le texte entendu.
 * v0.42 : [phrase] est la formulation connue reconnue ; [alternatives] les deux demandes entre
 * lesquelles Vera hésite quand la phrase n'est pas comprise faute de pouvoir trancher.
 */
data class Command(
    val intent: Intent,
    val argument: String? = null,
    val heard: String,
    val phrase: String? = null,
    val alternatives: List<Command> = emptyList(),
)

/**
 * Comprend une phrase reconnue : après normalisation, elle cherche la formulation connue
 * qu'elle contient, mot pour mot ou par ses mots-clés dans n'importe quel ordre (voir
 * [KeywordMatcher]). Les formulations viennent de `nlu/intents_fr.json`.
 *
 * « Vera, euh, quelle heure il est ? » → [Intent.TIME] ; « il est quelle heure maintenant » aussi.
 */
class IntentMatcher(val catalog: IntentCatalog) {
    private val wakeWord = TextNormalizer.normalize(catalog.motDeReveil)
    private val keywords = KeywordMatcher(
        catalog.intentions.flatMap { def ->
            def.phrases.map { KeywordMatcher.Entry(TextNormalizer.normalize(it), def.intention, def.argument, it) }
        },
    )

    fun match(said: String): Command {
        // v0.64 : erreurs d'écoute connues, corrigées avant tout (la suite voit la phrase corrigée)
        val heard = Mishearings.fix(said)
        val outcome = keywords.outcome(withoutWakeWord(TextNormalizer.normalize(heard)))
        val found = outcome.best?.entry
        return Command(
            intent = found?.intent ?: Intent.UNKNOWN,
            argument = found?.argument,
            heard = heard,
            phrase = found?.phrase,
            alternatives = outcome.rivals.map { Command(it.intent, it.argument, heard, it.phrase) },
        )
    }

    /**
     * Toutes les formulations connues, pour restreindre la reconnaissance vocale à ce vocabulaire
     * (bien plus fiable avec un petit modèle hors ligne). Chaque mot y figure aussi seul, pour que
     * la reconnaissance rende les mots connus dans l'ordre où ils sont dits (v0.23).
     */
    fun grammar(): List<String> = (
        catalog.intentions.flatMap { it.phrases } + catalog.motDeReveil +
            catalog.intentions.flatMap { def -> def.phrases.flatMap { it.split(' ') } } +
            FrenchNumbers.vocabulary + SpokenValues.vocabulary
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
