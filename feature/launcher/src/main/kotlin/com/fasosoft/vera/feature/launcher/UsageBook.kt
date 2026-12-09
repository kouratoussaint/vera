package com.fasosoft.vera.feature.launcher

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Applis ouvertes depuis le lanceur : compte et dernière ouverture, gardés sur l'autoradio
 * seulement, pour « Masquer les applis peu utilisées ».
 */
@Serializable
data class UsageBook(val since: Long, val opened: Map<String, Long> = emptyMap()) {
    fun opened(key: String, now: Long): UsageBook = copy(opened = opened + (key to now))

    /**
     * Applis à masquer : jamais ouvertes depuis le lanceur, ou pas depuis [UNUSED_DAYS] jours.
     * Rien n'est masqué pendant les [LEARNING_DAYS] premiers jours, ni les applis gardées
     * (raccourcis, Vera).
     */
    fun hidden(apps: List<AppEntry>, kept: Set<String>, now: Long): Set<String> {
        if (now - since < LEARNING_DAYS * DAY_MS) return emptySet()
        return apps
            .map { it.key }
            .filter { it !in kept }
            .filter { key -> opened[key]?.let { now - it > UNUSED_DAYS * DAY_MS } ?: true }
            .toSet()
    }

    fun encode(): String = JSON.encodeToString(serializer(), this)

    companion object {
        const val LEARNING_DAYS = 7L
        private val JSON = Json { ignoreUnknownKeys = true }

        /** Lit le carnet enregistré ; illisible ou absent, il repart de [now]. */
        fun decode(text: String?, now: Long): UsageBook =
            text?.let { runCatching { JSON.decodeFromString(serializer(), it) }.getOrNull() } ?: UsageBook(now)

        const val UNUSED_DAYS = 30L
        private const val DAY_MS = 86_400_000L
    }
}
