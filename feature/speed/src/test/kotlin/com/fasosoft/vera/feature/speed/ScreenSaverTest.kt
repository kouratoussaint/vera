package com.fasosoft.vera.feature.speed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenSaverTest {
    private val idle = ScreenSaver.IDLE_MS

    @Test
    fun `shows only when stopped, untouched for two minutes and enabled`() {
        assertTrue(ScreenSaver.shouldShow(true, idle, 0, null, driving = false))
        assertTrue(ScreenSaver.shouldShow(true, idle + 5, 5, 4, driving = false))
        assertFalse(ScreenSaver.shouldShow(true, idle - 1, 0, 0, driving = false))
        assertFalse(ScreenSaver.shouldShow(true, idle, 0, 5, driving = false))
        assertFalse(ScreenSaver.shouldShow(true, idle, 0, 0, driving = true))
        assertFalse(ScreenSaver.shouldShow(false, idle, 0, 0, driving = false))
    }

    @Test
    fun `the clock moves every minute and stays in the free margin`() {
        val positions = (0L until 120L).map { ScreenSaver.offset(it, 400, 200) }
        positions.forEach { (x, y) ->
            assertTrue(x in 0..400)
            assertTrue(y in 0..200)
        }
        positions.zipWithNext().forEach { (a, b) -> assertNotEquals(a, b) }
        assertTrue(positions.toSet().size > 100)
        assertEquals(ScreenSaver.offset(7, 400, 200), ScreenSaver.offset(7, 400, 200))
    }

    @Test
    fun `no margin means no move`() {
        assertEquals(0 to 0, ScreenSaver.offset(42, 0, 0))
        assertEquals(0, ScreenSaver.offset(42, 300, 0).second)
        assertEquals(0, ScreenSaver.offset(42, 0, 300).first)
    }
}
