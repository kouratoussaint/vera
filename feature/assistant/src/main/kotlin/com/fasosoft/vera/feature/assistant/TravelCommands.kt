package com.fasosoft.vera.feature.assistant

import com.fasosoft.vera.core.nlu.Command
import com.fasosoft.vera.core.nlu.Intent
import com.fasosoft.vera.core.nlu.SpokenPhone
import com.fasosoft.vera.core.nlu.TextNormalizer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Téléphone à la voix (v0.34) : l'assistant lit le numéro dicté ou le nom à appeler ; l'appli
 * cherche le nom dans le répertoire du téléphone (en mémoire seulement) et passe l'appel.
 */
object PhoneCommands {
    const val CALL = "appeler"
    const val DIAL = "composer"
    private val verbs = setOf("appelle", "appeler", "telephone", "compose", "composer", "appel", "numero")
    private val fillers =
        setOf("le", "la", "l", "a", "au", "un", "passe", "fais", "moi", "vera", "s", "il", "te", "plait")

    fun reply(command: Command): AssistantReply {
        val argument = command.argument.orEmpty()
        val number = SpokenPhone.number(command.heard)
        val name = name(command.heard).takeIf { argument == CALL && number == null }
        return when {
            argument != CALL && argument != DIAL -> phone(argument)
            number != null -> phone(argument, number = number)
            name != null -> phone(argument, name = name)
            // v0.42 : « Qui veux-tu appeler ? », la réponse suit
            else -> AssistantReply(
                DeviceSpeech.french.say("appelQui"),
                question = Question.Fill(Intent.PHONE, argument, if (argument == DIAL) "compose le" else "appelle"),
            )
        }
    }

    /** Nom dit après le verbe (« appelle maman » → « maman »), normalisé, ou null. */
    fun name(heard: String): String? {
        val words = TextNormalizer.normalize(heard).split(' ').filter { it.isNotEmpty() }
        val at = words.indexOfLast { it in verbs }
        return words.drop(at + 1).dropWhile { it in fillers }.joinToString(" ").takeIf { at >= 0 && it.isNotEmpty() }
    }

    /** « 70 12 34 56 » : un numéro dit par paires. */
    fun spoken(number: String): String = number.chunked(2).joinToString(" ")

    private fun phone(command: String, number: String? = null, name: String? = null) =
        AssistantReply(null, AssistantReply.Action.Phone(command, number, name))
}

/**
 * Itinéraires et services proches (v0.34) : « emmène-moi à Bobo-Dioulasso », « à la maison »,
 * « la station la plus proche ». Vera confie la recherche à l'appli de navigation de l'autoradio ;
 * elle ne garde aucun lieu ni aucune position.
 */
object NavigationCommands {
    private val triggers = setOf("emmene", "conduis", "itineraire", "guide", "va", "vais", "direction")
    private val fillers = setOf(
        "moi", "a", "au", "aux", "vers", "pour", "chez", "la", "le", "les", "l", "de", "du", "jusqu", "en", "vera",
    )

    val places: Places by lazy {
        val stream = checkNotNull(Places::class.java.getResourceAsStream("/assistant/lieux_fr.json")) {
            "Ressource introuvable : lieux_fr.json"
        }
        Json.decodeFromString(Places.serializer(), stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
    }

    fun reply(command: Command): AssistantReply {
        val service = command.argument?.takeIf { it in places.services }
        val asked = if (service != null) {
            places.services.getValue(service) to places.servicesDits.getValue(service)
        } else {
            destination(command.heard)
        }
        return asked?.let { (query, spoken) -> navigate(query, spoken, nearby = service != null) }
            ?: AssistantReply(
                DeviceSpeech.french.say("lieuQuel"),
                question = Question.Fill(Intent.NAVIGATE, null, "emmène-moi à"),
            )
    }

    /** Destination dite : (recherche pour l'appli de navigation, nom à dire), ou null. */
    fun destination(heard: String): Pair<String, String>? {
        val words = TextNormalizer.normalize(heard).split(' ').filter { it.isNotEmpty() }
        val at = words.indexOfLast { it in triggers }
        val rest = words.drop(at + 1).dropWhile {
            it in fillers
        }.joinToString(" ").takeIf { at >= 0 && it.isNotEmpty() }
        return rest?.let { said ->
            val city = (places.villes + places.etranger)
                .filter { said == key(it) || said.startsWith(key(it) + " ") }
                .maxByOrNull { it.length }
            val place = places.lieux.entries.firstOrNull { said == it.key }?.value
            when {
                place != null -> place to place
                city != null && city in places.etranger -> city to city
                city != null -> "$city, Burkina Faso" to city
                else -> said to said
            }
        }
    }

    /** Villes et lieux connus, pour que la reconnaissance vocale puisse les rendre (mots seuls aussi). */
    fun vocabulary(): List<String> {
        val names = (places.villes + places.etranger).map { it.lowercase(java.util.Locale.FRENCH) } + places.lieux.keys
        return names + names.flatMap { it.split(' ', '-', '\'') }.filter { it.length > 1 }
    }

    private fun key(name: String) = TextNormalizer.normalize(name)

    private fun navigate(query: String, spoken: String, nearby: Boolean) =
        AssistantReply(null, AssistantReply.Action.Navigate(query, spoken, nearby))
}

/** Lieux connus pour la navigation (`assistant/lieux_fr.json`). */
@Serializable
data class Places(
    val villes: List<String>,
    val etranger: List<String>,
    val lieux: Map<String, String>,
    val services: Map<String, String>,
    val servicesDits: Map<String, String>,
)
