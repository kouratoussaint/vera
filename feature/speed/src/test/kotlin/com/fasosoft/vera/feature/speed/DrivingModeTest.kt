package com.fasosoft.vera.feature.speed

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrivingModeTest {
    @Test
    fun `enters at 10 kmh and leaves after 15 s stopped`() {
        val mode = DrivingMode()
        assertFalse(mode.onSpeed(8, 0))
        assertTrue(mode.onSpeed(12, 1_000))
        assertTrue(mode.onSpeed(7, 2_000))
        assertTrue(mode.onSpeed(0, 3_000))
        assertTrue(mode.onSpeed(0, 17_000))
        assertFalse(mode.onSpeed(0, 18_000))
        assertFalse(mode.onSpeed(null, 40_000))
    }

    @Test
    fun `a short stop at a red light keeps the driving screen`() {
        val mode = DrivingMode()
        mode.onSpeed(40, 0)
        mode.onSpeed(0, 1_000)
        assertTrue(mode.onSpeed(0, 10_000))
        assertTrue(mode.onSpeed(15, 12_000))
        assertTrue(mode.onSpeed(0, 13_000))
        assertTrue(mode.onSpeed(0, 27_000))
        assertFalse(mode.onSpeed(0, 28_000))
    }
}
