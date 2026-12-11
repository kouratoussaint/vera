package com.fasosoft.vera.feature.assistant.trip

import com.fasosoft.vera.feature.followup.FuelSpeech
import com.fasosoft.vera.feature.followup.TripFuel
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Phrases du compagnon de route et des petites conversations, lues depuis `assistant/causerie_fr.json`. */
@Serializable
data class TalkPhrases(
    val finTrajet: String,
    val finTrajetPrenom: String,
    val pause: String,
    val pauseNuit: String,
    val noteTrajet: String,
    val minute: String,
    val minutes: String,
    val heure: String,
    val heures: String,
    val causerie: Map<String, List<String>>,
    val trajetCarburant: String,
    val trajetCarburantCout: String,
) {
    companion object {
        private const val FRENCH_RESOURCE = "/assistant/causerie_fr.json"

        fun loadFrench(): TalkPhrases {
            val stream = checkNotNull(TalkPhrases::class.java.getResourceAsStream(FRENCH_RESOURCE)) {
                "Ressource introuvable : $FRENCH_RESOURCE"
            }
            return Json.decodeFromString(serializer(), stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
        }
    }
}

/** Ce que Vera dit en fin de trajet, pour proposer une pause, et en petite conversation (F12). */
class TalkSpeech(private val phrases: TalkPhrases) {
    /** [fuel] : carburant du trajet, ajouté au bilan de fin de trajet quand il est connu (F26). */
    fun event(event: TripCompanion.Event, firstName: String, fuel: TripFuel? = null): String = when (event) {
        is TripCompanion.Event.Break ->
            (if (event.night) phrases.pauseNuit else phrases.pause).replace("{duree}", duration(event.drivingMinutes))
        is TripCompanion.Event.Arrived -> {
            val template = if (firstName.isBlank()) phrases.finTrajet else phrases.finTrajetPrenom
            val summary = template.replace("{prenom}", firstName.trim())
                .replace("{km}", event.km.toString())
                .replace("{duree}", duration(event.minutes))
            listOfNotNull(summary, fuel?.let(::fuelSentence)).joinToString(" ")
        }
    }

    /** v0.55 : « Note de conduite : 8 sur 10. », dite à l'arrivée après le bilan. */
    fun score(report: TripReport): String = phrases.noteTrajet.replace("{note}", report.score.toString())

    private fun fuelSentence(fuel: TripFuel): String {
        val liters = FuelSpeech.decimal(fuel.liters)
        return fuel.amount?.let {
            phrases.trajetCarburantCout.replace("{litres}", liters).replace("{montant}", it.toString())
        }
            ?: phrases.trajetCarburant.replace("{litres}", liters)
    }

    /** Une réplique du sujet [topic] ; [pick] choisit parmi les variantes (l'heure, par exemple). */
    fun smallTalk(topic: String?, pick: Int): String? =
        phrases.causerie[topic]?.takeIf { it.isNotEmpty() }?.let { it[Math.floorMod(pick, it.size)] }

    /** « 1 minute », « 25 minutes », « 1 heure », « 2 heures 15 ». */
    fun duration(minutes: Int): String {
        val hours = minutes / MINUTES_PER_HOUR
        val rest = minutes % MINUTES_PER_HOUR
        return when {
            hours == 0 -> if (rest == 1) phrases.minute else phrases.minutes.replace("{n}", rest.toString())
            else -> {
                val h = if (hours == 1) phrases.heure else phrases.heures.replace("{n}", hours.toString())
                if (rest == 0) h else "$h $rest"
            }
        }
    }

    companion object {
        private const val MINUTES_PER_HOUR = 60

        fun french() = TalkSpeech(TalkPhrases.loadFrench())
    }
}
