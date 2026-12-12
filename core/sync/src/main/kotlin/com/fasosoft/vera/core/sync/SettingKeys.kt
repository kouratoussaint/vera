package com.fasosoft.vera.core.sync

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Liste blanche des réglages que le téléphone peut changer (protocole 4). Jamais : internet, mot de
 * passe de sauvegarde, boîtiers OBD et CAN, essais, téléphones associés — toute autre clé est refusée.
 */
object SettingKeys {
    const val THEME = "theme"
    const val SPEED_ENABLED = "speed.enabled"
    const val SPEED_PROFILE = "speed.activeProfileId"
    const val SPEED_TOLERANCE = "speed.toleranceKmh"
    const val SPEED_DELAY = "speed.delaySeconds"
    const val SPEED_REMINDER = "speed.reminderSeconds"

    /** Seuil d'un profil : `speed.limit.<id du profil>`. */
    const val SPEED_LIMIT = "speed.limit."

    /** Annonce : `announce.appels`, `announce.clim`, `announce.bilan`, `announce.controles`, `announce.pause`. */
    const val ANNOUNCE = "announce."
    val ANNOUNCEMENTS = setOf("appels", "clim", "bilan", "controles", "pause")
    const val DRIVER_NAME = "driver.firstName"
    const val VEHICLE_NAME = "vehicle.name"
    const val FREE_LAYOUT = "freeLayout"

    private const val MAX_TEXT = 40
    private const val MAX_LAYOUT = 4_000
    private val INTS = setOf(SPEED_TOLERANCE, SPEED_DELAY, SPEED_REMINDER)
    private val TEXTS = setOf(THEME, SPEED_PROFILE, DRIVER_NAME, VEHICLE_NAME)

    fun allowed(key: String): Boolean = key in INTS ||
        key in TEXTS ||
        key == SPEED_ENABLED ||
        key == FREE_LAYOUT ||
        key.startsWith(SPEED_LIMIT) ||
        key.removePrefix(ANNOUNCE).let { it != key && it in ANNOUNCEMENTS }

    /** Vrai si [value] a le bon type pour [key] (déjà autorisée). Les bornes fines sont celles de Vera. */
    fun valid(key: String, value: JsonElement): Boolean {
        val primitive = value as? JsonPrimitive
        return when {
            key == FREE_LAYOUT ->
                value is JsonNull ||
                    primitive?.isString == true &&
                    primitive.content.length <= MAX_LAYOUT
            key in INTS || key.startsWith(SPEED_LIMIT) -> primitive?.isString == false && primitive.intOrNull != null
            key in TEXTS ->
                primitive?.isString == true &&
                    primitive.content.isNotBlank() &&
                    primitive.content.length <= MAX_TEXT
            else -> primitive?.isString == false && primitive.booleanOrNull != null
        }
    }
}
