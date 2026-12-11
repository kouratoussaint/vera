package com.fasosoft.vera.core.support

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** v0.54 : annonces des changements de la clim, sur les valeurs de la Corolla du porteur. */
class CanAirChangesTest {
    private val base = mapOf(
        10 to 1, 11 to 1, 16 to 0, 18 to 0, 19 to 1, 20 to 0, 21 to 2, 27 to 760, 65 to 0,
    )

    private fun state(vararg changed: Pair<Int, Int>) = CanAir.read(base + changed)

    private fun said(vararg changed: Pair<Int, Int>) = CanAirChanges.spoken(state(), state(*changed))

    @Test
    fun `one change, a few words`() {
        assertEquals("Ventilation 3.", said(21 to 3))
        assertEquals("Ventilation arrêtée.", said(21 to 0))
        assertEquals("26 degrés.", said(27 to 780))
        assertEquals("Clim coupée.", said(11 to 0))
        assertEquals("Air vers le visage et les pieds.", said(20 to 1))
        assertEquals("Dégivrage arrière allumé.", said(16 to 1))
        assertEquals("Désembuage du pare-brise.", said(65 to 1, 19 to 0))
        assertEquals("Clim allumée, ventilation 4.", CanAirChanges.spoken(state(11 to 0), state(21 to 4)))
    }

    @Test
    fun `nothing at first reading or without change`() {
        assertNull(CanAirChanges.spoken(null, state()))
        assertNull(CanAirChanges.spoken(state(), null))
        assertNull(said())
    }

    @Test
    fun `switching off says the whole state`() {
        assertEquals("La clim est éteinte.", said(10 to 0))
        assertEquals(
            "Clim allumée, ventilation 2, 24 degrés, air vers le visage.",
            CanAirChanges.spoken(state(10 to 0), state()),
        )
    }
}
