package com.fasosoft.vera.core.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Messages de la liaison, en JSON. [Hello], [Challenge] et [Refused] passent en clair (poignée de
 * main) ; tous les autres sont chiffrés. Lot M0 : poignée de main, mesures et compte rendu d'essai.
 */
@Serializable
sealed class SyncMessage {
    /** Téléphone → Vera : version, identifiant de l'association et nonce du téléphone. */
    @Serializable
    @SerialName("hello")
    data class Hello(val protocol: Int, val pairId: String, val nonce: String) : SyncMessage()

    /** Vera → téléphone : nonce de Vera ; la séance est chiffrée à partir d'ici. */
    @Serializable
    @SerialName("challenge")
    data class Challenge(val protocol: Int, val nonce: String) : SyncMessage()

    /** Vera → téléphone, en clair : liaison refusée (« version », « inconnu »). */
    @Serializable
    @SerialName("refused")
    data class Refused(val reason: String) : SyncMessage()

    /** Téléphone → Vera, premier message chiffré : il prouve que le téléphone a le secret. */
    @Serializable
    @SerialName("auth")
    data class Auth(val phoneName: String, val appVersion: String) : SyncMessage()

    /** Vera → téléphone : réponse chiffrée ; [moving] dit si la voiture roule (lecture seule alors). */
    @Serializable
    @SerialName("welcome")
    data class Welcome(val veraName: String, val veraVersion: String, val moving: Boolean) : SyncMessage()

    /** Mesure de l'aller-retour et du débit : Vera renvoie [payload] tel quel dans un [Pong]. */
    @Serializable
    @SerialName("ping")
    data class Ping(val seq: Int, val payload: String = "") : SyncMessage()

    @Serializable
    @SerialName("pong")
    data class Pong(val seq: Int, val payload: String = "") : SyncMessage()

    /** Téléphone → Vera : compte rendu d'un essai de liaison, pour le journal de Vera. */
    @Serializable
    @SerialName("report")
    data class Report(val text: String) : SyncMessage()

    /** Fin de séance, d'un côté ou de l'autre. */
    @Serializable
    @SerialName("bye")
    data object Bye : SyncMessage()

    companion object {
        private val json = Json {
            classDiscriminator = "type"
            ignoreUnknownKeys = true
        }

        fun encode(message: SyncMessage): ByteArray =
            json.encodeToString(serializer(), message).toByteArray(Charsets.UTF_8)

        fun decode(bytes: ByteArray): SyncMessage = try {
            json.decodeFromString(serializer(), bytes.toString(Charsets.UTF_8))
        } catch (error: SerializationException) {
            throw SyncException(SyncFailure.PROTOCOL, error)
        } catch (error: IllegalArgumentException) {
            throw SyncException(SyncFailure.PROTOCOL, error)
        }
    }
}
