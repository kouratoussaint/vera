package com.fasosoft.vera.feature.speed

import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Phrases de l'alerte de vitesse, lues depuis `speed/phrases_fr.json`. */
@Serializable
data class SpeedPhrases(
    val alerte: String,
    val changementProfil: String,
    val profilsParDefaut: List<SpeedProfile>,
    val profilActifParDefaut: String,
) {
    /** « Attention, 97 pour une limite de 90. » */
    fun alert(speedKmh: Int, limitKmh: Int): String = alerte
        .replace("{vitesse}", speedKmh.toString())
        .replace("{limite}", limitKmh.toString())

    /** « Mode ville : limite à 50. » */
    fun profileChanged(profile: SpeedProfile): String = changementProfil
        .replace("{profil}", profile.name.lowercase(Locale.FRENCH))
        .replace("{limite}", profile.limitKmh.toString())

    companion object {
        private const val FRENCH_RESOURCE = "/speed/phrases_fr.json"

        fun loadFrench(): SpeedPhrases {
            val stream = checkNotNull(SpeedPhrases::class.java.getResourceAsStream(FRENCH_RESOURCE)) {
                "Ressource introuvable : $FRENCH_RESOURCE"
            }
            val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return Json.decodeFromString(serializer(), text)
        }
    }
}
