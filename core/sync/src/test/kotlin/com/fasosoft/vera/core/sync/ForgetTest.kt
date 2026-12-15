package com.fasosoft.vera.core.sync

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.time.LocalDate
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Protocole 6 (demande 3) : le téléphone qui oublie Vera lui demande de retirer son association. */
class ForgetTest {
    private val qr = PairingCode.create("Vera", null, null)

    /** Une liaison réelle en mémoire ; Vera répond avec [handlers]. Renvoie le résultat du téléphone. */
    private fun <T> link(handlers: LinkHandlers, phone: (SecureLink) -> T): Pair<T, Int> {
        val phoneIn = PipedInputStream(BUFFER)
        val veraOut = PipedOutputStream(phoneIn)
        val veraIn = PipedInputStream(BUFFER)
        val phoneOut = PipedOutputStream(veraIn)
        var handled = -1
        val server = thread {
            try {
                val accepted = Handshake.accept(veraIn, veraOut, { qr.secret }, { WELCOME })
                handled = LinkResponder.serve(accepted.link, handlers)
            } catch (_: Exception) {
                // Fin de liaison
            } finally {
                runCatching { veraOut.close() }
            }
        }
        val (secure, _) = Handshake.connect(phoneIn, phoneOut, qr.credentials(), AUTH)
        val result = phone(secure)
        server.join(TIMEOUT)
        runCatching { secure.close() }
        return result to handled
    }

    @Test
    fun `forget retire l'association, Vera repond puis ferme la liaison`() {
        var removed = 0
        val (ok, handled) = link(LinkHandlers(onForget = { removed++ == 0 })) { ForgetSync.phone(it) }
        assertTrue(ok)
        assertEquals(1, removed)
        // Vera a fermé d'elle-même après « forgotten », sans attendre « bye »
        assertEquals(1, handled)
    }

    @Test
    fun `Vera qui ne peut pas retirer repond non`() {
        val (ok, _) = link(LinkHandlers(onForget = { false })) { ForgetSync.phone(it) }
        assertFalse(ok)
    }

    @Test
    fun `seance sous le protocole 6, le telephone n'envoie rien`() {
        val out = ByteArrayOutputStream()
        val key = ByteArray(KEY_BYTES)
        val old = SecureLink(
            ByteArrayInputStream(ByteArray(0)),
            out,
            ChannelCipher(key, ChannelCipher.PHONE_TO_VERA),
            ChannelCipher(key, ChannelCipher.VERA_TO_PHONE),
            protocol = ForgetSync.VERSION_FORGET - 1,
        )
        assertFalse(ForgetSync.phone(old))
        assertEquals(0, out.size())
    }

    @Test
    fun `les changements en attente du telephone retire sont abandonnes, pas ceux des autres`() {
        val book = ChangeBook()
        val today = LocalDate.of(2026, 12, 15)
        val fuel = ChangeSync.change(
            ChangeKinds.FUEL_ENTRY,
            FuelEntryChange("2026-12-15", 120_000, 40.0, 30_000, true),
            FuelEntryChange.serializer(),
            NOW,
        )
        val other = fuel.copy(id = "autre")
        book.receive(fuel, NOW, today, from = "a")
        book.receive(other, NOW, today, from = "b")
        assertEquals(1, book.abandon("a", NOW + 1))
        val states = book.recent(2).associate { it.change.id to it }
        assertEquals(ChangeStates.REJECTED, states.getValue(fuel.id).state)
        assertEquals(ChangeStates.FORGOTTEN, states.getValue(fuel.id).reason)
        assertEquals(ChangeStates.QUEUED, states.getValue("autre").state)
        // Un registre d'avant (sans téléphone) se relit
        assertNull(ChangeBook.load(ChangeBook().save()).recent(1).firstOrNull())
        assertEquals("b", ChangeBook.load(book.save()).pending().single().from)
    }

    private companion object {
        const val BUFFER = 1 shl 16
        const val TIMEOUT = 10_000L
        const val KEY_BYTES = 32
        const val NOW = 1_765_800_000_000L
        val AUTH = SyncMessage.Auth("Téléphone", "0.15.0")
        val WELCOME = SyncMessage.Welcome("Vera", "0.80.0", moving = false)
    }
}
