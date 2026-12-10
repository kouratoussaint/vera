package com.fasosoft.vera.feature.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LowFuelWatchTest {
    @Test
    fun `warns once after three low readings`() {
        val watch = LowFuelWatch()
        assertNull(watch.onLevel(14, null))
        assertNull(watch.onLevel(13, null))
        assertEquals(LowFuelWatch.Warning(13, null), watch.onLevel(13, null))
        assertNull(watch.onLevel(12, null))
    }

    @Test
    fun `a short range warns even with more fuel`() {
        val watch = LowFuelWatch()
        repeat(2) { assertNull(watch.onLevel(20, 45)) }
        assertEquals(LowFuelWatch.Warning(20, 45), watch.onLevel(20, 45))
    }

    @Test
    fun `sloshing fuel does not warn and a refill rearms`() {
        val watch = LowFuelWatch()
        assertNull(watch.onLevel(14, null))
        assertNull(watch.onLevel(18, null))
        assertNull(watch.onLevel(14, null))
        assertNull(watch.onLevel(14, null))
        assertEquals(14, watch.onLevel(14, null)?.percent)
        assertNull(watch.onLevel(60, null))
        repeat(2) { watch.onLevel(10, null) }
        assertEquals(10, watch.onLevel(10, null)?.percent)
        assertNull(watch.onLevel(null, null))
    }

    @Test
    fun `phrase gives the range when known`() {
        val speech = ObdSpeech.french()
        assertEquals(
            "Il reste environ 12 % de carburant, à peu près 40 kilomètres. Pense à faire le plein.",
            speech.lowFuel(LowFuelWatch.Warning(12, 40)),
        )
        assertEquals(
            "Il reste environ 12 % de carburant. Pense à faire le plein.",
            speech.lowFuel(LowFuelWatch.Warning(12, null)),
        )
    }
}
