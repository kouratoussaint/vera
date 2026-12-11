package com.fasosoft.vera.feature.assistant

import com.fasosoft.vera.core.nlu.Command
import com.fasosoft.vera.core.nlu.Intent
import com.fasosoft.vera.core.nlu.SpokenValues
import kotlinx.serialization.json.Json

/**
 * Réglages de l'autoradio à la voix (v0.33) : son, radio, source, luminosité, Wi-Fi, Bluetooth.
 * L'assistant lit la valeur dite (volume, fréquence) ; l'appli fait le réglage et dit le résultat
 * avec [DeviceSpeech].
 */
object DeviceCommands {
    const val VOLUME = "volume"
    const val FREQUENCY = "radio-frequence"

    /** Bande FM réglable, en MHz. */
    const val FM_MIN = 87.5
    const val FM_MAX = 108.0

    /** Volume de l'autoradio FYT : de 0 à 40. */
    const val VOLUME_MAX = 40

    fun reply(command: Command): AssistantReply {
        val argument = command.argument.orEmpty()
        return when (argument) {
            VOLUME -> SpokenValues.firstNumber(command.heard)?.takeIf { it in 0..VOLUME_MAX }
                ?.let { device(VOLUME, it.toDouble()) }
                ?: AssistantReply(
                    DeviceSpeech.french.say("volumeQuel"),
                    question = Question.Fill(Intent.DEVICE, VOLUME, "volume à"),
                )
            FREQUENCY -> tuning(command) ?: AssistantReply(DeviceSpeech.french.say("frequenceIncomprise"))
            else -> device(argument)
        }
    }

    /** Fréquence FM dite dans la phrase (« mets la radio 96.4 »), sinon null. */
    fun tuning(command: Command): AssistantReply? = SpokenValues.decimal(command.heard)
        ?.takeIf { it in FM_MIN..FM_MAX && (command.argument == FREQUENCY || command.argument == "RADIO") }
        ?.let { device(FREQUENCY, it) }

    private fun device(command: String, value: Double? = null) =
        AssistantReply(null, AssistantReply.Action.Device(command, value))
}

/** Ce que Vera dit après un réglage de l'autoradio (v0.33) ; phrases dans `assistant/autoradio_fr.json`. */
class DeviceSpeech(private val phrases: Map<String, String>) {
    /** Phrase [key], ses `{champs}` remplacés par [values]. */
    fun say(key: String, vararg values: Pair<String, String>): String =
        values.fold(phrases[key] ?: phrases.getValue("injoignable")) { text, (field, value) ->
            text.replace("{$field}", value)
        }

    /** « 96,4 » : une fréquence comme on la dit. */
    fun frequency(mhz: Double): String =
        if (mhz % 1.0 == 0.0) mhz.toInt().toString() else "%.1f".format(java.util.Locale.FRENCH, mhz)

    companion object {
        private const val FRENCH_RESOURCE = "/assistant/autoradio_fr.json"

        val french: DeviceSpeech by lazy {
            val stream = checkNotNull(DeviceSpeech::class.java.getResourceAsStream(FRENCH_RESOURCE)) {
                "Ressource introuvable : $FRENCH_RESOURCE"
            }
            DeviceSpeech(Json.decodeFromString(stream.bufferedReader(Charsets.UTF_8).use { it.readText() }))
        }
    }
}
