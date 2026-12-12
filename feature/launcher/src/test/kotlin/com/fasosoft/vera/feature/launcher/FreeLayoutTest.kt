package com.fasosoft.vera.feature.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeLayoutTest {
    private val core = FreeLayout.start("core")

    @Test
    fun `start layout fits without overlap`() {
        FreeLayout.START.forEach { assertFalse(it.id, FreeLayout.collides(it, FreeLayout.START)) }
        assertEquals(FreeLayout.START, FreeLayout.decode(null))
    }

    @Test
    fun `moves snap to the grid and stay inside`() {
        assertEquals(core.copy(x = 192, y = 112), FreeLayout.moved(core, 197f, 110f))
        assertEquals(
            core.copy(x = FreeLayout.RIGHT - core.w, y = FreeLayout.BOTTOM - core.h),
            FreeLayout.moved(core, 2000f, 2000f),
        )
        assertEquals(core.copy(x = 16, y = 96), FreeLayout.moved(core, -50f, -50f))
    }

    @Test
    fun `resizing keeps the allowed sizes`() {
        val small = FreeLayout.resized(core, 10f, 10f)
        assertEquals(448, small.w)
        assertEquals(264, small.h)
        assertEquals(0.8f, FreeLayout.scale(small), 0.01f)
        val big = FreeLayout.resized(core.copy(x = 16, y = 96), 2000f, 2000f)
        assertEquals(896, big.w)
        assertEquals(528, big.h)
    }

    @Test
    fun `overlaps are refused and hidden blocks free their place`() {
        val onSpeed = core.copy(x = 700)
        assertTrue(FreeLayout.collides(onSpeed, FreeLayout.START))
        val hidden = FreeLayout.START.map { if (it.id == "speed") it.copy(hidden = true) else it }
        assertFalse(FreeLayout.collides(onSpeed, hidden))
    }

    @Test
    fun `saved layout comes back, broken ones start again`() {
        val blocks = FreeLayout.START.map { if (it.id == "trip") it.copy(hidden = true) else it }
        assertEquals(blocks, FreeLayout.decode(FreeLayout.encode(blocks)))
        val broken = FreeLayout.START.map { if (it.id == "core") it.copy(x = 700) else it }
        assertEquals(FreeLayout.START, FreeLayout.decode(FreeLayout.encode(broken)))
        assertEquals(FreeLayout.START, FreeLayout.decode("n'importe quoi;core:1,2"))
    }
}
