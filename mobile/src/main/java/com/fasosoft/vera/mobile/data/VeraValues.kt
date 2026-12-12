package com.fasosoft.vera.mobile.data

import com.fasosoft.vera.core.sync.ProfileData
import com.fasosoft.vera.core.sync.SettingKeys
import com.fasosoft.vera.core.sync.SettingsData
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

/** Une valeur de réglage de Vera telle qu'affichée, et si elle attend d'être appliquée par Vera. */
internal data class Valued<T>(val value: T, val pending: Boolean)

/**
 * Réglages de Vera vus du téléphone (liste blanche du protocole 4) : la copie de Vera, recouverte par
 * les changements encore en attente ([pending] : clé → dernière valeur demandée).
 */
internal class VeraValues(private val settings: SettingsData, private val pending: Map<String, JsonElement>) {
    fun theme(): Valued<String> = text(SettingKeys.THEME, settings.theme)

    fun limit(profile: ProfileData): Valued<Int> {
        val asked = (pending[SettingKeys.SPEED_LIMIT + profile.id] as? JsonPrimitive)?.intOrNull
        return Valued(asked ?: profile.limitKmh, asked != null)
    }

    fun announce(name: String): Valued<Boolean> {
        val asked = (pending[SettingKeys.ANNOUNCE + name] as? JsonPrimitive)?.booleanOrNull
        return Valued(asked ?: settings.announcements[name] ?: true, asked != null)
    }

    fun text(key: String, current: String): Valued<String> {
        val asked = (pending[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
        return Valued(asked ?: current, asked != null)
    }

    companion object {
        /** Thèmes de Vera (`VeraTheme`), dans l'ordre de l'autoradio. */
        val THEMES = listOf(
            "AURORE" to "Aurore",
            "CARBONE" to "Carbone",
            "HARMATTAN" to "Harmattan",
            "LAGON" to "Lagon",
            "NEON" to "Néon",
            "CADRAN" to "Cadran",
            "HORIZON" to "Horizon",
            "COURSE" to "Course",
            "SYNAPSE" to "Synapse",
        )

        /** Annonces de Vera ([SettingKeys.ANNOUNCEMENTS]) et leur nom. */
        val ANNOUNCEMENTS = listOf(
            "appels" to "Appels",
            "clim" to "Clim",
            "bilan" to "Bilan de trajet",
            "controles" to "Contrôles de la semaine",
            "pause" to "Pause",
        )

        /** Bornes des seuils de vitesse sur Vera (`SpeedSettings.LIMIT_RANGE`) et grand pas. */
        val LIMITS = 20..200
        const val LIMIT_STEP = 5

        fun themeName(key: String) = THEMES.firstOrNull { it.first == key }?.second ?: key.lowercase()
            .replaceFirstChar { it.uppercase() }
    }
}
