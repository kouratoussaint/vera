package com.fasosoft.vera.mobile

import com.fasosoft.vera.mobile.navigation.BackStack
import com.fasosoft.vera.mobile.navigation.ExitGuard
import com.fasosoft.vera.mobile.ui.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bouton retour : écran précédent, puis quitter sur double appui. */
class RetourTest {
    @Test
    fun `retour aux onglets precedents dans l'ordre`() {
        val stack = BackStack<Tab>()
        stack.move(Tab.HOME, Tab.FUEL)
        stack.move(Tab.FUEL, Tab.TRIPS)
        stack.move(Tab.TRIPS, Tab.SETTINGS)
        assertEquals(Tab.TRIPS, stack.back())
        assertEquals(Tab.FUEL, stack.back())
        assertEquals(Tab.HOME, stack.back())
        assertNull(stack.back())
    }

    @Test
    fun `un onglet revisite n'apparait qu'une fois`() {
        val stack = BackStack<Tab>()
        stack.move(Tab.HOME, Tab.FUEL)
        stack.move(Tab.FUEL, Tab.TRIPS)
        stack.move(Tab.TRIPS, Tab.FUEL)
        assertEquals(listOf(Tab.HOME, Tab.TRIPS), stack.items)
    }

    @Test
    fun `quitter sur double appui en moins de 2 s`() {
        var now = 10_000L
        val guard = ExitGuard { now }
        assertFalse(guard.press())
        now += 1_500L
        assertTrue(guard.press())
    }

    @Test
    fun `un appui trop tardif avertit de nouveau`() {
        var now = 0L
        val guard = ExitGuard { now }
        assertFalse(guard.press())
        now += 2_500L
        assertFalse(guard.press())
        now += 500L
        assertTrue(guard.press())
    }

    @Test
    fun `un autre geste annule l'avertissement`() {
        var now = 0L
        val guard = ExitGuard { now }
        assertFalse(guard.press())
        guard.reset()
        now += 100L
        assertFalse(guard.press())
    }
}
