package com.fasosoft.vera.core.sync

import java.net.URLDecoder
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.Base64

/**
 * Contenu du QR code « Associer un téléphone » (ADR 0041) : identifiant de l'association, secret
 * aléatoire de 32 octets, nom de Vera, et de quoi trouver l'autoradio en Bluetooth (adresse si
 * Android la donne, sinon son nom Bluetooth). Protocole 2 : [expiresAt], fin de validité en
 * secondes depuis 1970, deux minutes après l'affichage. Exemple :
 * `vera://associer?v=2&id=0f3a…&s=…&exp=1765569600&nom=Vera&bt=AA:BB:CC:DD:EE:FF&btn=CAR`.
 */
class PairingCode(
    val pairId: String,
    val secret: ByteArray,
    val veraName: String,
    val address: String?,
    val bluetoothName: String?,
    val expiresAt: Long? = null,
) {
    fun text(): String = buildList {
        add("v=${SyncProtocol.QR_VERSION}")
        add("id=$pairId")
        add("s=${Base64.getUrlEncoder().withoutPadding().encodeToString(secret)}")
        expiresAt?.let { add("exp=$it") }
        add("nom=${encode(veraName)}")
        address?.let { add("bt=$it") }
        bluetoothName?.let { add("btn=${encode(it)}") }
    }.joinToString("&", prefix = PREFIX)

    fun credentials() = PhoneCredentials(pairId, secret)

    /** Vrai quand le code n'est plus valable à [nowSeconds] (un code sans fin de validité l'est toujours). */
    fun expired(nowSeconds: Long): Boolean = expiresAt?.let { nowSeconds > it } ?: false

    companion object {
        private const val PREFIX = "vera://associer?"
        private const val ID_BYTES = 8
        private const val MAX_TEXT = 512
        private const val MAX_NAME = 64
        private const val MILLIS = 1000L
        private val ID = Regex("^[0-9a-f]{16}$")
        private val ADDRESS = Regex("^([0-9A-F]{2}:){5}[0-9A-F]{2}$")

        /** Adresse que donne Android 8 et plus aux applis sans droit spécial : inutilisable. */
        const val HIDDEN_ADDRESS = "02:00:00:00:00:00"

        fun create(
            veraName: String,
            address: String?,
            bluetoothName: String?,
            random: SecureRandom = SecureRandom(),
            nowSeconds: Long = System.currentTimeMillis() / MILLIS,
        ): PairingCode {
            val id = ByteArray(ID_BYTES).also(random::nextBytes).joinToString("") { "%02x".format(it) }
            val secret = ByteArray(SyncProtocol.SECRET_BYTES).also(random::nextBytes)
            return PairingCode(
                id,
                secret,
                veraName.take(MAX_NAME),
                usable(address),
                bluetoothName?.take(MAX_NAME),
                nowSeconds + SyncProtocol.PAIRING_SECONDS,
            )
        }

        /** Relit un QR code ; rien si ce n'est pas un QR code de Vera de cette version. */
        fun parse(text: String): PairingCode? {
            if (!text.startsWith(PREFIX) || text.length > MAX_TEXT) return null
            val fields = text.removePrefix(PREFIX).split('&').mapNotNull { part ->
                part.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] }
            }.toMap()
            val secret = fields["s"]?.let { runCatching { Base64.getUrlDecoder().decode(it) }.getOrNull() }
            val expiresAt = fields["exp"]?.toLongOrNull()
            val valid = fields["v"] == SyncProtocol.QR_VERSION.toString() &&
                fields["id"]?.matches(ID) == true &&
                secret?.size == SyncProtocol.SECRET_BYTES &&
                expiresAt != null
            return if (valid && secret != null) {
                PairingCode(
                    fields.getValue("id"),
                    secret,
                    fields["nom"]?.let(::decode)?.take(MAX_NAME) ?: "Vera",
                    usable(fields["bt"]),
                    fields["btn"]?.let(::decode)?.take(MAX_NAME),
                    expiresAt,
                )
            } else {
                null
            }
        }

        private fun usable(address: String?) =
            address?.uppercase()?.takeIf { it.matches(ADDRESS) && it != HIDDEN_ADDRESS }

        /**
         * v0.71.1 : avec le nom du jeu de caractères en texte. `encode(String, Charset)` n'existe
         * qu'à partir d'Android 13 : l'autoradio (Android 8.1, API 27) plantait à « Associer ».
         */
        private const val UTF_8 = "UTF-8"

        private fun encode(text: String) = URLEncoder.encode(text, UTF_8)

        private fun decode(text: String) = runCatching { URLDecoder.decode(text, UTF_8) }.getOrNull()
    }
}
