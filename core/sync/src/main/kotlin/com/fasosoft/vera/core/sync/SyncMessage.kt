package com.fasosoft.vera.core.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/**
 * Messages de la liaison, en JSON. [Hello], [Challenge] et [Refused] passent en clair (poignée de
 * main) ; tous les autres sont chiffrés. Lot M0 : poignée de main, mesures et compte rendu d'essai ;
 * protocole 2 : confirmation de l'association ([Confirm], [Paired]) ; protocole 3 : données
 * ([Pull], [Snapshot], [Delta], [Synced]) ; protocole 4 : changements ([Change], [Ack]).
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

    /**
     * Vera → téléphone : réponse chiffrée ; [moving] dit si la voiture roule (lecture seule alors).
     * Protocole 2 : [pairing] vrai à la première liaison d'un QR code, le code à 6 chiffres suit.
     */
    @Serializable
    @SerialName("welcome")
    data class Welcome(
        val veraName: String,
        val veraVersion: String,
        val moving: Boolean,
        val pairing: Boolean = false,
    ) : SyncMessage()

    /** Protocole 2, téléphone → Vera : le conducteur a vu [code] (6 chiffres) sur le téléphone. */
    @Serializable
    @SerialName("confirm")
    data class Confirm(val code: String) : SyncMessage()

    /** Protocole 2, Vera → téléphone : association enregistrée ([accepted]) ou non, avec le motif. */
    @Serializable
    @SerialName("paired")
    data class Paired(val accepted: Boolean, val reason: String? = null) : SyncMessage()

    /**
     * Protocole 3, téléphone → Vera : demande des données. [known] : pour chaque section, ce que le
     * téléphone a déjà (identifiant → empreinte) ; une section absente est demandée en entier.
     * [places] : le téléphone accepte les positions des trajets (il faut aussi l'accord sur Vera).
     */
    @Serializable
    @SerialName("pull")
    data class Pull(val known: Map<String, Map<String, String>> = emptyMap(), val places: Boolean = false) :
        SyncMessage()

    /** Protocole 3, Vera → téléphone : une section entière (la partie 1 remplace la copie). */
    @Serializable
    @SerialName("snapshot")
    data class Snapshot(
        val section: String,
        val readAt: Long,
        val items: List<SyncItem>,
        val part: Int = 1,
        val parts: Int = 1,
    ) : SyncMessage()

    /** Protocole 3, Vera → téléphone : éléments ajoutés ou modifiés, identifiants retirés. */
    @Serializable
    @SerialName("delta")
    data class Delta(
        val section: String,
        val readAt: Long,
        val upserts: List<SyncItem> = emptyList(),
        val removed: List<String> = emptyList(),
        val part: Int = 1,
        val parts: Int = 1,
    ) : SyncMessage()

    /** Protocole 3, Vera → téléphone : fin de l'envoi, empreinte de chaque section pour vérifier la copie. */
    @Serializable
    @SerialName("synced")
    data class Synced(val readAt: Long, val digests: Map<String, String>) : SyncMessage()

    /**
     * Protocole 4, téléphone → Vera : un changement ([ChangeKinds]) avec son identifiant (UUID),
     * envoyé de nouveau tant que son état n'est pas définitif (Vera répond toujours le même état).
     * [basis] : empreinte de l'élément que le téléphone a vu (voir [ChangeCheck.basisItem]).
     */
    @Serializable
    @SerialName("change")
    data class Change(
        val id: String,
        val kind: String,
        val payload: JsonElement,
        val createdAt: Long,
        val basis: String? = null,
    ) : SyncMessage()

    /** Protocole 4, Vera → téléphone : état ([ChangeStates]) des changements [ids], motif et heure. */
    @Serializable
    @SerialName("ack")
    data class Ack(val ids: List<String>, val state: String, val reason: String? = null, val at: Long? = null) :
        SyncMessage()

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
