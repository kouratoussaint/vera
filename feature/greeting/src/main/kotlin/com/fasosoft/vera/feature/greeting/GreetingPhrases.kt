package com.fasosoft.vera.feature.greeting

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Phrases de la salutation, lues depuis `greeting/phrases_fr.json`.
 * Les modèles utilisent les variables {salutation}, {prenom}, {date}, {heure} et {conseil}.
 */
@Serializable
data class GreetingPhrases(
    val titre: String,
    val modele: String,
    val salutations: Map<DayPeriod, String>,
    val conseils: Map<DayPeriod, String>,
    val heures: HourWords,
    val premierDuMois: String,
    /** v1.1.0 : rappel de la ceinture, dit juste après la salutation du démarrage. */
    val ceinture: String = "",
) {
    init {
        DayPeriod.entries.forEach { period ->
            require(period in salutations) { "Salutation manquante pour $period" }
            require(period in conseils) { "Conseil manquant pour $period" }
        }
    }

    @Serializable
    data class HourWords(val minuit: String, val midi: String, val une: String, val pluriel: String)

    companion object {
        private const val FRENCH_RESOURCE = "/greeting/phrases_fr.json"

        /** Charge les phrases françaises livrées avec le module. */
        fun loadFrench(): GreetingPhrases {
            val stream = checkNotNull(GreetingPhrases::class.java.getResourceAsStream(FRENCH_RESOURCE)) {
                "Ressource introuvable : $FRENCH_RESOURCE"
            }
            val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return Json.decodeFromString(serializer(), text)
        }
    }
}
