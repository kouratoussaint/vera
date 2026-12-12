package com.fasosoft.vera.core.sync

import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import java.util.Base64

/** Ce que le téléphone garde de la Vera associée : l'identifiant de l'association et le secret. */
class PhoneCredentials(val pairId: String, val secret: ByteArray)

/** Une liaison acceptée par Vera : le téléphone s'est fait connaître et a prouvé son secret. */
class Accepted(val link: SecureLink, val pairId: String, val auth: SyncMessage.Auth)

/**
 * Poignée de main (ADR 0041) : le téléphone envoie son nonce, Vera le sien, chacun dérive les clés
 * de séance du secret et des deux nonces ; le premier message chiffré du téléphone (« auth ») prouve
 * qu'il a le secret, la réponse chiffrée de Vera (« welcome ») prouve qu'elle l'a aussi.
 */
object Handshake {
    const val REFUSED_VERSION = "version"
    const val REFUSED_UNKNOWN = "inconnu"

    /** Côté téléphone. */
    fun connect(
        input: InputStream,
        output: OutputStream,
        credentials: PhoneCredentials,
        auth: SyncMessage.Auth,
        random: SecureRandom = SecureRandom(),
    ): Pair<SecureLink, SyncMessage.Welcome> {
        val phoneNonce = nonce(random)
        writePlain(output, SyncMessage.Hello(SyncProtocol.VERSION, credentials.pairId, encode(phoneNonce)))
        val challenge = challenge(input)
        val keys = SessionKeys.derive(credentials.secret, phoneNonce, decodeNonce(challenge.nonce), credentials.pairId)
        val (sealer, opener) = keys.phone()
        val link = SecureLink(input, output, sealer, opener)
        link.send(auth)
        val welcome = link.receive() as? SyncMessage.Welcome ?: throw SyncException(SyncFailure.PROTOCOL)
        return link to welcome
    }

    /** Côté Vera : [secretFor] donne le secret d'une association, ou rien si elle est inconnue. */
    fun accept(
        input: InputStream,
        output: OutputStream,
        secretFor: (String) -> ByteArray?,
        welcome: () -> SyncMessage.Welcome,
        random: SecureRandom = SecureRandom(),
    ): Accepted {
        val hello = readPlain(input) as? SyncMessage.Hello ?: throw SyncException(SyncFailure.PROTOCOL)
        if (hello.protocol != SyncProtocol.VERSION) refuse(output, REFUSED_VERSION, SyncFailure.VERSION)
        val secret = secretFor(hello.pairId) ?: refuse(output, REFUSED_UNKNOWN, SyncFailure.UNKNOWN_PHONE)
        val phoneNonce = decodeNonce(hello.nonce)
        val veraNonce = nonce(random)
        writePlain(output, SyncMessage.Challenge(SyncProtocol.VERSION, encode(veraNonce)))
        val (sealer, opener) = SessionKeys.derive(secret, phoneNonce, veraNonce, hello.pairId).vera()
        val link = SecureLink(input, output, sealer, opener)
        val auth = link.receive() as? SyncMessage.Auth ?: throw SyncException(SyncFailure.PROTOCOL)
        link.send(welcome())
        return Accepted(link, hello.pairId, auth)
    }

    private fun challenge(input: InputStream): SyncMessage.Challenge = when (val answer = readPlain(input)) {
        is SyncMessage.Challenge -> answer
        is SyncMessage.Refused -> throw SyncException(refusal(answer.reason))
        else -> throw SyncException(SyncFailure.PROTOCOL)
    }

    private fun refuse(output: OutputStream, reason: String, failure: SyncFailure): Nothing {
        runCatching { writePlain(output, SyncMessage.Refused(reason)) }
        throw SyncException(failure)
    }

    private fun refusal(reason: String) = when (reason) {
        REFUSED_VERSION -> SyncFailure.VERSION
        REFUSED_UNKNOWN -> SyncFailure.UNKNOWN_PHONE
        else -> SyncFailure.PROTOCOL
    }

    private fun writePlain(output: OutputStream, message: SyncMessage) =
        Frames.write(output, SyncMessage.encode(message))

    private fun readPlain(input: InputStream): SyncMessage = SyncMessage.decode(Frames.read(input))

    private fun nonce(random: SecureRandom) = ByteArray(SyncProtocol.NONCE_BYTES).also(random::nextBytes)

    private fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    private fun decodeNonce(text: String): ByteArray {
        val bytes = runCatching { Base64.getDecoder().decode(text) }.getOrNull()
        if (bytes?.size != SyncProtocol.NONCE_BYTES) throw SyncException(SyncFailure.PROTOCOL)
        return bytes
    }
}
