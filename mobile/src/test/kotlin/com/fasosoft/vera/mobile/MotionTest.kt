package com.fasosoft.vera.mobile

import com.fasosoft.vera.mobile.motion.Easing
import com.fasosoft.vera.mobile.ui.Formats
import org.junit.Assert.assertEquals
import org.junit.Test

/** Mouvement et mise en forme : compteur, cascade, sens des onglets, nombres à la française. */
class MotionTest {
    @Test
    fun `le compteur part de zero et se pose sur sa valeur`() {
        assertEquals(0L, Easing.countUp(148_320, 0f))
        assertEquals(148_320L, Easing.countUp(148_320, 1f))
        assertEquals(129_780L, Easing.countUp(148_320, 0.5f))
        assertEquals(148_320L, Easing.countUp(148_320, 2f))
    }

    @Test
    fun `cartes en cascade et sens des onglets`() {
        assertEquals(listOf(80L, 140L, 200L, 260L, 320L), (0..4).map(Easing::cascadeDelay))
        assertEquals(1, Easing.direction(0, 3))
        assertEquals(-1, Easing.direction(4, 1))
    }

    @Test
    fun `nombres comme sur les maquettes`() {
        assertEquals("148 320", Formats.thousands(148_320))
        assertEquals("1 240", Formats.thousands(1_240))
        assertEquals("850", Formats.thousands(850))
        assertEquals("−2 000", Formats.thousands(-2_000))
        assertEquals(92_162L, Formats.miles(148_320))
    }
}
