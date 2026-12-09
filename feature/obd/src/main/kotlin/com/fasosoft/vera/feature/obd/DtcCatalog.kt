package com.fasosoft.vera.feature.obd

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Un code défaut expliqué ; [serious] : à faire vérifier sans attendre. */
data class Dtc(val code: String, val description: String, val serious: Boolean)

/**
 * Explications en français des codes défaut génériques les plus courants, lues depuis
 * `obd/codes_fr.json`. Un code absent est décrit par sa famille (allumage, dépollution…).
 */
@Serializable
class DtcCatalog(private val codes: Map<String, Entry>, private val familles: Map<String, String>) {
    @Serializable
    data class Entry(val texte: String, val grave: Boolean = false)

    fun explain(code: String): Dtc {
        codes[code]?.let { return Dtc(code, it.texte, it.grave) }
        val family = listOf(code.take(FAMILY_LENGTH), code.take(2), code.take(1)).firstNotNullOfOrNull(familles::get)
        return Dtc(code, family ?: code, serious = false)
    }

    companion object {
        private const val FAMILY_LENGTH = 3

        fun loadFrench(): DtcCatalog = Json.decodeFromString(serializer(), obdResource("/obd/codes_fr.json"))
    }
}

internal fun obdResource(path: String): String {
    val stream = checkNotNull(DtcCatalog::class.java.getResourceAsStream(path)) { "Ressource introuvable : $path" }
    return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
}
