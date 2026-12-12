package com.fasosoft.vera.core.sync

import java.security.MessageDigest
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/**
 * Un élément d'une section (un plein, un trajet, le véhicule…) : son identifiant, l'empreinte de son
 * contenu et le contenu en JSON. L'empreinte permet de n'envoyer que ce qui a changé.
 */
@Serializable
data class SyncItem(val id: String, val hash: String, val data: JsonElement) {
    /** Vrai si l'empreinte correspond bien au contenu reçu. */
    fun intact(): Boolean = hash == SyncHash.of(data)

    fun <T> decode(serializer: KSerializer<T>): T = SyncHash.json.decodeFromJsonElement(serializer, data)

    companion object {
        fun <T> of(id: String, value: T, serializer: KSerializer<T>): SyncItem {
            val data = SyncHash.json.encodeToJsonElement(serializer, value)
            return SyncItem(id, SyncHash.of(data), data)
        }
    }
}

/** Empreintes : SHA-256 du JSON, 16 caractères hexadécimaux par élément, 64 pour une section. */
object SyncHash {
    private const val ITEM_CHARS = 16

    internal val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun of(data: JsonElement): String = sha256(data.toString()).take(ITEM_CHARS)

    /** Empreinte d'une section entière : identique des deux côtés quand les copies sont identiques. */
    fun digest(items: Collection<SyncItem>): String =
        sha256(items.sortedBy { it.id }.joinToString("\n") { "${it.id}:${it.hash}" })

    private fun sha256(text: String): String = MessageDigest.getInstance("SHA-256")
        .digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
}
