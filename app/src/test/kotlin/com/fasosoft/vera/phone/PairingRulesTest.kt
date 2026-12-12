package com.fasosoft.vera.phone

import com.fasosoft.vera.core.sync.SyncFailure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** v0.69 : association à l'arrêt seulement, trois téléphones au plus, QR code de deux minutes. */
class PairingRulesTest {
    private fun phone(id: String, pending: Boolean = false, exp: Long = 0) =
        PairedPhone(id, if (pending) null else "Téléphone $id", 0, 0, 0, exp)

    @Test
    fun `le bouton se bloque en roulant ou a trois telephones`() {
        val two = listOf(phone("a"), phone("b"))
        assertNull(PairingRules.blocked(two, moving = false))
        assertEquals(SyncFailure.MOVING, PairingRules.blocked(two, moving = true))
        val three = two + phone("c")
        assertEquals(SyncFailure.FULL, PairingRules.blocked(three, moving = false))
        // Un QR code en attente ne compte pas
        assertNull(PairingRules.blocked(two + phone("d", pending = true), moving = false))
    }

    @Test
    fun `une liaison d'association est refusee si le QR a expire, en roulant ou au quatrieme`() {
        val qr = phone("q", pending = true, exp = 1_120)
        assertNull(PairingRules.check(listOf(qr), "q", 1_100, moving = false))
        assertEquals(SyncFailure.EXPIRED, PairingRules.check(listOf(qr), "q", 1_121, moving = false))
        assertEquals(SyncFailure.MOVING, PairingRules.check(listOf(qr), "q", 1_100, moving = true))
        val full = listOf(phone("a"), phone("b"), phone("c"), qr)
        assertEquals(SyncFailure.FULL, PairingRules.check(full, "q", 1_100, moving = false))
        // Un téléphone déjà associé se relie toujours, même en roulant (lecture seule)
        assertNull(PairingRules.check(full, "a", 9_999, moving = true))
        assertNull(PairingRules.check(full, "inconnu", 0, moving = false))
    }

    @Test
    fun `compte a rebours`() {
        assertEquals(120, PairingRules.remaining(1_120, 1_000))
        assertEquals(0, PairingRules.remaining(1_120, 2_000))
    }
}
