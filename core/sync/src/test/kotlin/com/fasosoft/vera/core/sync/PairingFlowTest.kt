package com.fasosoft.vera.core.sync

import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Protocole 2 : code à 6 chiffres, « confirm » / « paired », refus (expiré, roule, complet). */
class PairingFlowTest {
    private class Duplex {
        val phoneIn = PipedInputStream(BUFFER)
        val veraOut = PipedOutputStream(phoneIn)
        val veraIn = PipedInputStream(BUFFER)
        val phoneOut = PipedOutputStream(veraIn)
    }

    private class Outcome {
        val code = AtomicReference<String>()
        val saved = AtomicReference<Boolean>()
        val failure = AtomicReference<SyncFailure>()
    }

    private val qr = PairingCode.create("Vera", null, null)
    private val auth = SyncMessage.Auth("Téléphone de Toussaint", "0.2.0")
    private val welcome = SyncMessage.Welcome("Vera", "0.69.0", moving = false)

    private fun vera(duplex: Duplex, outcome: Outcome, check: SyncFailure? = null, decide: () -> String?) = thread {
        try {
            val accepted = Handshake.accept(
                duplex.veraIn,
                duplex.veraOut,
                { qr.secret },
                { welcome },
                gate = PairingGate(check = { check }, pairing = { true }),
            )
            outcome.code.set(accepted.link.confirmCode)
            outcome.saved.set(PairingFlow.vera(accepted.link, decide))
        } catch (error: SyncException) {
            outcome.failure.set(error.reason)
        } finally {
            duplex.veraOut.close()
        }
    }

    @Test
    fun `le meme code a 6 chiffres des deux cotes, puis association acceptee`() {
        val duplex = Duplex()
        val outcome = Outcome()
        val server = vera(duplex, outcome) { null }
        val (link, hello) = Handshake.connect(duplex.phoneIn, duplex.phoneOut, qr.credentials(), auth)
        assertTrue(hello.pairing)
        assertTrue(link.confirmCode.matches(Regex("\\d{6}")))
        val paired = PairingFlow.phone(link)
        server.join(TIMEOUT)
        assertTrue(paired.accepted)
        assertEquals(link.confirmCode, outcome.code.get())
        assertEquals(true, outcome.saved.get())
    }

    @Test
    fun `le conducteur repond non, rien n'est enregistre`() {
        val duplex = Duplex()
        val outcome = Outcome()
        val server = vera(duplex, outcome) { PairingFlow.DECLINED }
        val (link, _) = Handshake.connect(duplex.phoneIn, duplex.phoneOut, qr.credentials(), auth)
        val error = assertThrows(SyncException::class.java) { PairingFlow.phone(link) }
        server.join(TIMEOUT)
        assertEquals(SyncFailure.DECLINED, error.reason)
        assertEquals(false, outcome.saved.get())
    }

    @Test
    fun `la voiture se met a rouler pendant l'association`() {
        val duplex = Duplex()
        val outcome = Outcome()
        val server = vera(duplex, outcome) { PairingFlow.MOVING }
        val (link, _) = Handshake.connect(duplex.phoneIn, duplex.phoneOut, qr.credentials(), auth)
        assertEquals(SyncFailure.MOVING, assertThrows(SyncException::class.java) { PairingFlow.phone(link) }.reason)
        server.join(TIMEOUT)
        assertEquals(false, outcome.saved.get())
    }

    @Test
    fun `un code faux est refuse sans demander au conducteur`() {
        val duplex = Duplex()
        val outcome = Outcome()
        var asked = false
        val server = vera(duplex, outcome) { null.also { asked = true } }
        val (link, _) = Handshake.connect(duplex.phoneIn, duplex.phoneOut, qr.credentials(), auth)
        link.send(SyncMessage.Confirm("000000".takeIf { it != link.confirmCode } ?: "111111"))
        val paired = link.receive() as SyncMessage.Paired
        server.join(TIMEOUT)
        assertFalse(paired.accepted)
        assertEquals(PairingFlow.WRONG_CODE, paired.reason)
        assertFalse(asked)
    }

    @Test
    fun `QR code expire, voiture qui roule, quatrieme telephone, refus avec la raison`() {
        for (failure in listOf(SyncFailure.EXPIRED, SyncFailure.MOVING, SyncFailure.FULL)) {
            val duplex = Duplex()
            val outcome = Outcome()
            val server = vera(duplex, outcome, check = failure) { null }
            val error = assertThrows(SyncException::class.java) {
                Handshake.connect(duplex.phoneIn, duplex.phoneOut, qr.credentials(), auth)
            }
            server.join(TIMEOUT)
            assertEquals(failure, error.reason)
            assertEquals(failure, outcome.failure.get())
        }
    }

    @Test
    fun `le code change a chaque liaison, comme les cles`() {
        val codes = List(20) {
            val duplex = Duplex()
            val outcome = Outcome()
            val server = vera(duplex, outcome) { null }
            val (link, _) = Handshake.connect(duplex.phoneIn, duplex.phoneOut, qr.credentials(), auth)
            assertTrue(PairingFlow.phone(link).accepted)
            server.join(TIMEOUT)
            link.confirmCode
        }
        // 20 associations sur 20, et des codes qui ne se répètent pas (au hasard près)
        assertTrue(codes.toSet().size >= 18)
    }

    @Test
    fun `derivation du code, affichage en deux groupes`() {
        val secret = ByteArray(32) { it.toByte() }
        val a = ByteArray(16) { 1 }
        val b = ByteArray(16) { 2 }
        val code = ConfirmCode.derive(secret, a, b)
        assertEquals(code, ConfirmCode.derive(secret, a, b))
        assertNotEquals(code, ConfirmCode.derive(secret, b, a))
        assertEquals(6, code.length)
        assertEquals("482 913", ConfirmCode.display("482913"))
        assertEquals("12", ConfirmCode.display("12"))
    }

    private companion object {
        const val BUFFER = 1 shl 20
        const val TIMEOUT = 10_000L
    }
}
