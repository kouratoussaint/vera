package com.fasosoft.vera.feature.followup

import org.junit.Assert.assertEquals
import org.junit.Test

/** v0.45 : miles affichés à côté du kilométrage. */
class MilesTest {
    @Test
    fun `kilometers to miles, rounded`() {
        assertEquals(0, Miles.fromKm(0))
        assertEquals(1, Miles.fromKm(2))
        assertEquals(62, Miles.fromKm(100))
        assertEquals(92_162, Miles.fromKm(148_320))
    }
}
