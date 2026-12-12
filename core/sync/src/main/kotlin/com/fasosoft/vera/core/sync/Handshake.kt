package com.fasosoft.vera.core.sync

import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import java.util.Base64

/** Ce que le téléphone garde de la Vera associée : l'identifiant de l'association et le secret. */
class PhoneCredentials(val pairId: String, val secret: ByteArray)

/**
 * Protocole 2, côté Vera : [check] peut refuser une association (QR code expiré, voiture qui roule,
 * trois téléphones déjà) ; [pairing] dit si c'est la première liaison d'un QR code (le code à
 * 6 chiffres suit alors) ; [random] tire le nonce de Vera.
 */
class PairingGate(
    val check: (String) -> SyncFailure? = { null },
    val pairing: (String) -> Boolean = { false },
    val random: SecureRandom = SecureRandom(),
)

/** Une liaison acceptée par Vera : le téléphone s'est fait connaître et a prouvé son secret. */
class Accepted(val link: SecureLink, val pairId: String, val auth: SyncMessage.Auth)

/**
 * Poignée de main (ADR 0041) : le téléphone envoie son nonce, Vera le sien, chacun dérive les clés
 * de séance du secret et des deux nonces ; le premier message chiffré du téléphone (« auth ») prouve
 * qu'il a le secret, la réponse chiffrée de Vera (« welcome ») prouve qu'elle l'a aussi.
 * Protocole 2 : les clés restent neuves à chaque liaison ; le code à 6 chiffres de la séance
 * ([SecureLink.confirmCode]) sert à la première, celle de l'association ([PairingFlow]).
 */
object Handshake {
    const val REFUSED_VERSION = "version"
    const val REFUSED_UNKNOWN = "inconnu"
    const val REFUSED_EXPIRED = "expire"
    const val REFUSED_MOVING = "roule"
    const val REFUSED_FULL = "complet"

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
        val veraNonce = decodeNonce(challenge.nonce)
        val keys = SessionKeys.derive(credentials.secret, phoneNonce, veraNonce, credentials.pairId)
        val (sealer, opener) = keys.phone()
        val code = ConfirmCode.derive(credentials.secret, phoneNonce, veraNonce)
        val link = SecureLink(input, output, sealer, opener, code, minOf(SyncProtocol.VERSION, challenge.protocol))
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
        gate: PairingGate = PairingGate(),
    ): Accepted {
        val hello = readPlain(input) as? SyncMessage.Hello ?: throw SyncException(SyncFailure.PROTOCOL)
        if (hello.protocol !in SyncProtocol.MIN_VERSION..SyncProtocol.VERSION) {
            refuse(output, REFUSED_VERSION, SyncFailure.VERSION)
        }
        val secret = secretFor(hello.pairId) ?: refuse(output, REFUSED_UNKNOWN, SyncFailure.UNKNOWN_PHONE)
        gate.check(hello.pairId)?.let { refuse(output, Refusals.reasonOf(it), it) }
        val phoneNonce = decodeNonce(hello.nonce)
        val veraNonce = nonce(gate.random)
        writePlain(output, SyncMessage.Challenge(SyncProtocol.VERSION, encode(veraNonce)))
        val keys = SessionKeys.derive(secret, phoneNonce, veraNonce, hello.pairId, hello.protocol)
        val (sealer, opener) = keys.vera()
        val code = ConfirmCode.derive(secret, phoneNonce, veraNonce)
        val link = SecureLink(input, output, sealer, opener, code, hello.protocol)
        val auth = link.receive() as? SyncMessage.Auth ?: throw SyncException(SyncFailure.PROTOCOL)
        link.send(welcome().copy(pairing = gate.pairing(hello.pairId)))
        return Accepted(link, hello.pairId, auth)
    }

    private fun challenge(input: InputStream): SyncMessage.Challenge = when (val answer = readPlain(input)) {
        is SyncMessage.Challenge -> answer
        is SyncMessage.Refused -> throw SyncException(Refusals.failureOf(answer.reason))
        else -> throw SyncException(SyncFailure.PROTOCOL)
    }

    private fun refuse(output: OutputStream, reason: String, failure: SyncFailure): Nothing {
        runCatching { writePlain(output, SyncMessage.Refused(reason)) }
        throw SyncException(failure)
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
