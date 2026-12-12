package com.fasosoft.vera.core.sync

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkTest {
    private class Duplex {
        val phoneIn = PipedInputStream(BUFFER)
        val veraOut = PipedOutputStream(phoneIn)
        val veraIn = PipedInputStream(BUFFER)
        val phoneOut = PipedOutputStream(veraIn)
    }

    private val code = PairingCode.create("Vera", null, null)
    private val auth = SyncMessage.Auth("Téléphone de Toussaint", "0.1.0")
    private val welcome = SyncMessage.Welcome("Vera", "0.67.0", moving = false)

    /** Vera dans son propre fil : accepte, répond, puis ferme sa sortie comme le ferait la prise. */
    private fun vera(duplex: Duplex, secret: ByteArray?, outcome: AtomicReference<Any?>, reports: MutableList<String>) =
        thread {
            try {
                val accepted = Handshake.accept(duplex.veraIn, duplex.veraOut, { secret }, { welcome })
                outcome.set(accepted.auth)
                LinkResponder.serve(accepted.link) { reports += it }
            } catch (error: SyncException) {
                outcome.set(error.reason)
            } finally {
                duplex.veraOut.close()
            }
        }

    @Test
    fun `seance complete chiffree avec mesures et compte rendu`() {
        val duplex = Duplex()
        val outcome = AtomicReference<Any?>()
        val reports = mutableListOf<String>()
        val server = vera(duplex, code.secret, outcome, reports)
        val (link, hello) = Handshake.connect(duplex.phoneIn, duplex.phoneOut, code.credentials(), auth)
        assertEquals(welcome, hello)
        val probe = LinkProbe.run(link, pings = 3, bulk = 2)
        assertEquals(3, probe.roundTripsMs.size)
        assertTrue(probe.bulkBytes > 2 * 2 * LinkProbe.BULK_BYTES)
        assertTrue(probe.kilobytesPerSecond >= 0)
        assertTrue(probe.medianRoundTripMs >= 0)
        link.send(SyncMessage.Report("Essai de liaison : 1/1"))
        link.close()
        server.join(TIMEOUT)
        assertEquals(auth, outcome.get())
        assertEquals(listOf("Essai de liaison : 1/1"), reports)
    }

    @Test
    fun `un telephone inconnu est refuse`() {
        val duplex = Duplex()
        val outcome = AtomicReference<Any?>()
        val server = vera(duplex, null, outcome, mutableListOf())
        val error = assertThrows(SyncException::class.java) {
            Handshake.connect(duplex.phoneIn, duplex.phoneOut, code.credentials(), auth)
        }
        server.join(TIMEOUT)
        assertEquals(SyncFailure.UNKNOWN_PHONE, error.reason)
        assertEquals(SyncFailure.UNKNOWN_PHONE, outcome.get())
    }

    @Test
    fun `un mauvais secret ne passe pas`() {
        val duplex = Duplex()
        val outcome = AtomicReference<Any?>()
        val server = vera(duplex, ByteArray(32) { 1 }, outcome, mutableListOf())
        val error = assertThrows(SyncException::class.java) {
            Handshake.connect(duplex.phoneIn, duplex.phoneOut, code.credentials(), auth)
        }
        server.join(TIMEOUT)
        assertEquals(SyncFailure.BAD_KEY, outcome.get())
        assertEquals(SyncFailure.CLOSED, error.reason)
    }

    @Test
    fun `une autre version du protocole est refusee avec la raison`() {
        val hello = SyncMessage.encode(SyncMessage.Hello(1, code.pairId, "AAAAAAAAAAAAAAAAAAAAAA=="))
        val input = ByteArrayInputStream(ByteArrayOutputStream().also { Frames.write(it, hello) }.toByteArray())
        val output = ByteArrayOutputStream()
        val error = assertThrows(SyncException::class.java) {
            Handshake.accept(input, output, { code.secret }, { welcome })
        }
        assertEquals(SyncFailure.VERSION, error.reason)
        val refused = SyncMessage.decode(Frames.read(ByteArrayInputStream(output.toByteArray())))
        assertEquals(SyncMessage.Refused(Handshake.REFUSED_VERSION), refused)
        // Et le téléphone comprend ce refus
        val phoneInput = ByteArrayInputStream(output.toByteArray())
        val phoneError = assertThrows(SyncException::class.java) {
            Handshake.connect(phoneInput, ByteArrayOutputStream(), code.credentials(), auth)
        }
        assertEquals(SyncFailure.VERSION, phoneError.reason)
    }

    @Test
    fun `trames trop grandes, coupees ou illisibles`() {
        val big = ByteArrayInputStream(byteArrayOf(0x7f, 0, 0, 0))
        assertEquals(SyncFailure.TOO_LARGE, assertThrows(SyncException::class.java) { Frames.read(big) }.reason)
        val cut = ByteArrayInputStream(byteArrayOf(0, 0, 0, 9, 1))
        assertEquals(SyncFailure.CLOSED, assertThrows(SyncException::class.java) { Frames.read(cut) }.reason)
        val tooBig = ByteArray(SyncProtocol.MAX_FRAME + 1)
        assertThrows(SyncException::class.java) { Frames.write(ByteArrayOutputStream(), tooBig) }
        val garbage = "{\"type\":\"inconnu\"}".toByteArray()
        assertEquals(
            SyncFailure.PROTOCOL,
            assertThrows(SyncException::class.java) {
                SyncMessage.decode(garbage)
            }.reason,
        )
        assertEquals(SyncMessage.Bye, SyncMessage.decode(SyncMessage.encode(SyncMessage.Bye)))
        val badNonce = SyncMessage.encode(SyncMessage.Hello(SyncProtocol.VERSION, code.pairId, "court"))
        val input = ByteArrayInputStream(ByteArrayOutputStream().also { Frames.write(it, badNonce) }.toByteArray())
        assertThrows(SyncException::class.java) {
            Handshake.accept(input, ByteArrayOutputStream(), { code.secret }, { welcome })
        }
    }

    @Test
    fun `bilan d'un essai de vingt connexions`() {
        val attempts = List(19) { LinkAttempt(true, "ouvert", 800L + it * 10, 40, 60) } +
            LinkAttempt(false, failure = "délai dépassé")
        assertEquals(19, LinkStats.succeeded(attempts))
        val text = LinkStats.summary(attempts)
        assertTrue(text, text.startsWith("Essai de liaison : 19/20 · connexion 0,9 s (médiane), 1,0 s (max)"))
        assertTrue(text, text.endsWith("canal ouvert ×19 · échecs : délai dépassé ×1"))
        assertEquals(
            "Essai de liaison : 0/1 · échecs : refus ×1",
            LinkStats.summary(listOf(LinkAttempt(false, failure = "refus"))),
        )
        assertEquals(0, LinkStats.median(emptyList()))
        assertEquals(15, LinkStats.median(listOf(20, 10)))
        assertFalse(LinkStats.channels(attempts).isEmpty())
        assertNull(LinkAttempt(true).failure)
    }

    private companion object {
        const val BUFFER = 1 shl 20
        const val TIMEOUT = 10_000L
    }
}
