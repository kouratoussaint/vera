package com.fasosoft.vera.feature.speed

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Un profil de vitesse nommé, par exemple « Ville », limité à 50 km/h. */
@Serializable
data class SpeedProfile(val id: String, val name: String, val limitKmh: Int)

/**
 * Réglages de l'alerte de vitesse (F13). Toutes les valeurs sont bornées pour rester sûres.
 */
@Serializable
data class SpeedSettings(
    val enabled: Boolean = true,
    val profiles: List<SpeedProfile>,
    val activeProfileId: String,
    val toleranceKmh: Int = DEFAULT_TOLERANCE_KMH,
    val delaySeconds: Int = DEFAULT_DELAY_SECONDS,
    val reminderSeconds: Int = DEFAULT_REMINDER_SECONDS,
) {
    init {
        require(profiles.size >= MIN_PROFILES) { "Il faut au moins $MIN_PROFILES profils" }
        require(profiles.any { it.id == activeProfileId }) { "Profil actif inconnu : $activeProfileId" }
    }

    val activeProfile: SpeedProfile get() = profiles.first { it.id == activeProfileId }

    fun withEnabled(value: Boolean) = copy(enabled = value)

    fun withActiveProfile(id: String) = if (profiles.any { it.id == id }) copy(activeProfileId = id) else this

    /** Passe au profil suivant, en boucle (Ville → Route → Autoroute → Ville). */
    fun withNextProfile(): SpeedSettings {
        val index = profiles.indexOfFirst { it.id == activeProfileId }
        return copy(activeProfileId = profiles[(index + 1) % profiles.size].id)
    }

    fun withLimit(id: String, limitKmh: Int) = copy(
        profiles = profiles.map { if (it.id == id) it.copy(limitKmh = limitKmh.coerceIn(LIMIT_RANGE)) else it },
    )

    fun withTolerance(value: Int) = copy(toleranceKmh = value.coerceIn(TOLERANCE_RANGE))

    fun withDelay(value: Int) = copy(delaySeconds = value.coerceIn(DELAY_RANGE))

    fun withReminder(value: Int) = copy(reminderSeconds = value.coerceIn(REMINDER_RANGE))

    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        const val MIN_PROFILES = 2

        /** Grand pas des limites (v0.21) ; le petit pas est de 1 km/h. */
        const val LIMIT_STEP_KMH = 5
        const val REMINDER_STEP_SECONDS = 10
        const val DEFAULT_TOLERANCE_KMH = 3
        const val DEFAULT_DELAY_SECONDS = 3
        const val DEFAULT_REMINDER_SECONDS = 30
        val LIMIT_RANGE = 20..200

        /** Négatif (v0.21) : l'alerte part avant la limite, par exemple à 48 km/h pour 50. */
        val TOLERANCE_RANGE = -10..10
        val DELAY_RANGE = 1..10
        val REMINDER_RANGE = 10..120

        private val json = Json { ignoreUnknownKeys = true }

        /** Réglages d'usine : profils lus dans les phrases françaises. */
        fun defaults(phrases: SpeedPhrases) = SpeedSettings(
            profiles = phrases.profilsParDefaut,
            activeProfileId = phrases.profilActifParDefaut,
        )

        /** Relit des réglages enregistrés ; `null` si le texte est absent ou invalide. */
        fun fromJsonOrNull(text: String?): SpeedSettings? =
            text?.let { runCatching { json.decodeFromString(serializer(), it) }.getOrNull() }
    }
}
