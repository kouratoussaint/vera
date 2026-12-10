package com.fasosoft.vera.feature.speed

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Un profil de vitesse nommé, par exemple « Ville », limité à 50 km/h. [alarmSeconds] : durée
 * maximale du signal en boucle (v0.38) ; absente, celle du profil d'usine ([SpeedSettings.alarmSeconds]).
 */
@Serializable
data class SpeedProfile(val id: String, val name: String, val limitKmh: Int, val alarmSeconds: Int? = null)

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

    /** Durée maximale du signal en boucle (v0.38) : 45 s en ville, 1 min sur route, 1 min 30 sur autoroute. */
    fun alarmSeconds(profile: SpeedProfile = activeProfile): Int =
        (profile.alarmSeconds ?: DEFAULT_ALARM_SECONDS[profile.id] ?: OTHER_ALARM_SECONDS).coerceIn(ALARM_RANGE)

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

        /** Grand pas du rappel (v0.38) ; le petit pas est de 1 s. */
        const val REMINDER_STEP_SECONDS = 5
        const val DEFAULT_TOLERANCE_KMH = 3
        const val DEFAULT_DELAY_SECONDS = 3
        const val DEFAULT_REMINDER_SECONDS = 30
        val LIMIT_RANGE = 20..200

        /** Négatif (v0.21) : l'alerte part avant la limite, par exemple à 48 km/h pour 50. */
        val TOLERANCE_RANGE = -10..10
        val DELAY_RANGE = 1..10
        val REMINDER_RANGE = 5..180

        /** Signal en boucle (v0.38), par profil d'usine. */
        val DEFAULT_ALARM_SECONDS = mapOf("ville" to 45, "route" to 60, "autoroute" to 90)
        const val OTHER_ALARM_SECONDS = 60
        val ALARM_RANGE = 10..300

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
