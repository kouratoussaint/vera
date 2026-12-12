package com.fasosoft.vera.core.sync

import java.io.PipedInputStream
import java.io.PipedOutputStream
import kotlin.concurrent.thread
import kotlin.random.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Protocole 5 : la sauvegarde chiffrée de Vera copiée sur le téléphone, reprise, et rendue à Vera. */
class BackupTest {
    private class Duplex {
        val phoneIn = PipedInputStream(BUFFER)
        val veraOut = PipedOutputStream(phoneIn)
        val veraIn = PipedInputStream(BUFFER)
        val phoneOut = PipedOutputStream(veraIn)
    }

    private val qr = PairingCode.create("Vera", null, null)
    private val content = MAGIC + Random(7).nextBytes(300_000)
    private val blob = BackupBlob("vera-sauvegarde-2026-12-12.vera", content, NOW)
    private val stored = mutableMapOf<String, ByteArray>()
    private val receiver = BackupReceiver(
        check = { it.size > MAGIC.size && it.copyOfRange(0, MAGIC.size).contentEquals(MAGIC) },
        store = { name, bytes -> null.also { stored[name] = bytes } },
    )

    /** Une liaison : Vera répond avec [handlers], le téléphone fait [phone]. */
    private fun <T> link(handlers: (Duplex) -> LinkHandlers, phone: (SecureLink) -> T): T {
        val duplex = Duplex()
        val server = thread {
            try {
                val accepted = Handshake.accept(duplex.veraIn, duplex.veraOut, { qr.secret }, { WELCOME })
                LinkResponder.serve(accepted.link, handlers(duplex))
            } catch (_: Exception) {
                // Fin de liaison
            } finally {
                runCatching { duplex.veraOut.close() }
            }
        }
        val (link, _) = Handshake.connect(duplex.phoneIn, duplex.phoneOut, qr.credentials(), AUTH)
        val result = phone(link)
        runCatching { link.close() }
        server.join(TIMEOUT)
        return result
    }

    private val serving = { _: Duplex ->
        LinkHandlers(onBackup = { BackupTransfer.answer(it, blob) }, receiver = receiver)
    }

    @Test
    fun `la sauvegarde arrive entiere, puis le telephone sait qu'il l'a deja`() {
        assertEquals(3, blob.info().chunks)
        val first = link(serving) { BackupSync.download(it) } as BackupDownload.Complete
        assertArrayEquals(content, first.bytes)
        assertEquals(blob.sha256, first.info.sha256)
        assertEquals(blob.name, first.info.name)
        val again = link(serving) { BackupSync.download(it, known = blob.sha256) }
        assertTrue(again is BackupDownload.UpToDate)
    }

    @Test
    fun `sans mot de passe sur Vera, pas de sauvegarde`() {
        val none = link({ LinkHandlers(onBackup = { BackupTransfer.answer(it, null) }) }) { BackupSync.download(it) }
        assertEquals(BackupTransfer.NO_PASSWORD, (none as BackupDownload.Unavailable).reason)
    }

    @Test
    fun `liaison coupee en route, l'envoi reprend ou il s'etait arrete`() {
        var asked = -1
        val cut = { duplex: Duplex ->
            LinkHandlers(
                onBackup = { pull ->
                    asked = pull.from
                    BackupTransfer.answer(pull, blob).take(2) + sequence<SyncMessage> { duplex.veraOut.close() }
                },
            )
        }
        val partial = (link(cut) { BackupSync.download(it) } as BackupDownload.Partial).partial
        assertEquals(0, asked)
        assertEquals(1, partial.chunks)
        val counting = { _: Duplex ->
            LinkHandlers(onBackup = { pull ->
                asked = pull.from
                BackupTransfer.answer(pull, blob)
            })
        }
        val done = link(counting) { BackupSync.download(it, partial = partial) } as BackupDownload.Complete
        assertEquals(1, asked)
        assertArrayEquals(content, done.bytes)
        // Une autre sauvegarde faite entre-temps : la reprise repart du début
        val other = BackupBlob("vera-sauvegarde-2026-12-13.vera", MAGIC + Random(8).nextBytes(1_000), NOW)
        val fresh = link({ LinkHandlers(onBackup = { BackupTransfer.answer(it, other) }) }) {
            BackupSync.download(it, partial = partial)
        } as BackupDownload.Complete
        assertEquals(other.sha256, fresh.info.sha256)
    }

    @Test
    fun `le telephone rend la sauvegarde a Vera, qui la verifie`() {
        val ok = link(serving) { BackupSync.upload(it, blob.name, content) }
        assertTrue(ok.ok)
        assertEquals(content.size.toLong(), ok.received)
        assertArrayEquals(content, stored[blob.name])
        val notBackup = link(serving) { BackupSync.upload(it, "autre.vera", Random(9).nextBytes(10)) }
        assertFalse(notBackup.ok)
        assertEquals(BackupTransfer.NOT_BACKUP, notBackup.reason)
        assertNull(stored["autre.vera"])
        val tooBig = receiver.push(SyncMessage.BackupPush("x", BackupTransfer.MAX_SIZE + 1, "0"))
        assertEquals(BackupTransfer.TOO_BIG, tooBig.reason)
        assertEquals(BackupTransfer.TOO_BIG, receiver.push(SyncMessage.BackupPush("x", 0, "0")).reason)
    }

    @Test
    fun `chaque morceau tient dans une trame`() {
        val big = BackupBlob("b", Random(3).nextBytes(BackupTransfer.CHUNK * 2), NOW)
        assertTrue(
            SyncMessage.encode(SyncMessage.Chunk(big.sha256, 0, big.chunk(0).data)).size < SyncProtocol.MAX_FRAME,
        )
        assertEquals(2, BackupTransfer.chunks(big.bytes.size.toLong()))
        assertEquals(1, BackupTransfer.chunks(1))
    }

    private companion object {
        const val BUFFER = 1 shl 20
        const val TIMEOUT = 10_000L
        const val NOW = 1_765_569_600_000L
        val MAGIC = "VERASAV1".toByteArray(Charsets.US_ASCII)
        val AUTH = SyncMessage.Auth("Téléphone", "0.6.0")
        val WELCOME = SyncMessage.Welcome("Vera", "0.72.0", moving = false)
    }
}
