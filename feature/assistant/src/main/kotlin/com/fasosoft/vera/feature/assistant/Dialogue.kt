package com.fasosoft.vera.feature.assistant

import com.fasosoft.vera.core.nlu.Command
import com.fasosoft.vera.core.nlu.Intent
import com.fasosoft.vera.core.nlu.TextNormalizer
import java.time.Duration
import java.time.LocalDateTime
import kotlinx.serialization.json.Json

/** Question posée par Vera (v0.42) ; la phrase suivante y répond. */
sealed interface Question {
    /**
     * Il manque un mot (« Qui veux-tu appeler ? », « Où veux-tu aller ? », « Quel volume ? ») :
     * la réponse est comprise comme « [prefix] réponse » pour l'intention [intent].
     */
    data class Fill(val intent: Intent, val argument: String?, val prefix: String) : Question

    /** Action à risque : « oui » la fait, « non » l'abandonne. */
    data class Confirm(val reply: AssistantReply) : Question

    /** Deux demandes possibles : « le premier » ou « le deuxième ». */
    data class Choose(val options: List<Command>) : Question

    /** Plusieurs contacts pour le nom dit (au plus trois) : un rang ou un mot du nom. */
    data class Contact(val names: List<String>) : Question
}

/**
 * Dialogue à deux tours (v0.42) : quand Vera pose une question, la phrase suivante, dite dans les
 * [ANSWER_SECONDS] secondes, y répond ; sinon elle est comprise comme une nouvelle demande. Vera
 * demande aussi confirmation avant une action à risque ([risk]).
 */
class Dialogue(private val assistant: Assistant) {
    private val phrases get() = assistant.dialogue
    private var open: Question? = null
    private var askedAt: LocalDateTime = LocalDateTime.MIN

    /** Vrai si une question attend sa réponse. */
    val waiting: Boolean get() = open != null

    fun respond(heard: String, context: AssistantContext): AssistantReply {
        val question = open?.takeIf { Duration.between(askedAt, context.now).seconds <= ANSWER_SECONDS }
        open = null
        val matched = assistant.understand(heard)
        val reply = question?.let { answer(it, matched, context) } ?: confirmed(assistant.respond(matched, context))
        reply.question?.let { ask(it, context.now) }
        return reply
    }

    /** Question posée par l'appli (contact incertain). */
    fun ask(question: Question, now: LocalDateTime) {
        open = question
        askedAt = now
    }

    /** Oublie la question en cours (fin de conversation). */
    fun forget() {
        open = null
    }

    /** Réponse à [question], ou null si la phrase est une nouvelle demande. */
    private fun answer(question: Question, matched: Command, context: AssistantContext): AssistantReply? = when {
        matched.intent == Intent.NO -> AssistantReply(phrases.say("abandon"))
        question is Question.Confirm -> question.reply.takeIf { matched.intent == Intent.YES }
        question is Question.Choose -> rank(matched)?.let(question.options::getOrNull)
            ?.let { confirmed(assistant.respond(it, context)) }
        question is Question.Contact -> contact(question, matched)
        question is Question.Fill && (matched.intent == Intent.UNKNOWN || matched.intent == question.intent) ->
            assistant.respond(
                Command(question.intent, question.argument, "${question.prefix} ${matched.heard}"),
                context,
            )
        else -> null
    }

    /** « le premier » → 0 ; « oui » vaut le premier. */
    private fun rank(matched: Command): Int? = when (matched.intent) {
        Intent.YES -> 0
        Intent.CHOICE -> matched.argument?.toIntOrNull()?.minus(1)
        else -> null
    }

    private fun contact(question: Question.Contact, matched: Command): AssistantReply? {
        val byRank = rank(matched)?.let(question.names::getOrNull)
        val words = TextNormalizer.normalize(matched.heard).split(' ').filter { it.length >= MIN_NAME_WORD }
        val byWord = question.names.filter { name ->
            val parts = TextNormalizer.normalize(name).split(' ')
            words.any { it in parts }
        }.singleOrNull()
        return (byRank ?: byWord)?.let {
            AssistantReply(null, AssistantReply.Action.Phone(PhoneCommands.CALL, name = it))
        }
    }

    /** Une action à risque devient une question ; la réponse « oui » la fera. */
    private fun confirmed(reply: AssistantReply): AssistantReply {
        val key = risk(reply.action) ?: return reply
        val volume = (reply.action as? AssistantReply.Action.Device)?.value?.toInt()?.toString().orEmpty()
        return AssistantReply(phrases.say(key, "volume" to volume), question = Question.Confirm(reply))
    }

    companion object {
        /** Une réponse dite plus de 20 secondes après la question est une nouvelle demande. */
        const val ANSWER_SECONDS = 20L

        /** Volume à partir duquel Vera demande confirmation (sur 40). */
        const val LOUD_VOLUME = 35
        private const val MIN_NAME_WORD = 3

        /** Clé de la question de confirmation si [action] est à risque, sinon null. */
        fun risk(action: AssistantReply.Action): String? {
            val device = action as? AssistantReply.Action.Device ?: return null
            return when {
                device.command == "bluetooth-off" -> "confirmeBluetooth"
                device.command == "wifi-off" -> "confirmeWifi"
                device.command == DeviceCommands.VOLUME && (device.value ?: 0.0) >= LOUD_VOLUME -> "confirmeVolume"
                else -> null
            }
        }
    }
}

/** Phrases du dialogue (v0.42), dans `assistant/dialogue_fr.json`. */
class DialoguePhrases(private val phrases: Map<String, String>) {
    /** Phrase [key], ses `{champs}` remplacés par [values]. */
    fun say(key: String, vararg values: Pair<String, String>): String =
        values.fold(phrases.getValue(key)) { text, (field, value) -> text.replace("{$field}", value) }

    companion object {
        private const val FRENCH_RESOURCE = "/assistant/dialogue_fr.json"

        fun loadFrench(): DialoguePhrases {
            val stream = checkNotNull(DialoguePhrases::class.java.getResourceAsStream(FRENCH_RESOURCE)) {
                "Ressource introuvable : $FRENCH_RESOURCE"
            }
            val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return DialoguePhrases(Json.decodeFromString<Map<String, String>>(text))
        }
    }
}
