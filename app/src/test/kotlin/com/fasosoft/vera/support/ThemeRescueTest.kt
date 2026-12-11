package com.fasosoft.vera.support

import java.time.Instant
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeRescueTest {
    private val now = Instant.parse("2026-12-11T17:00:00Z")

    @Test
    fun deuxPlantagesRapprochesRemettentAurore() {
        assertTrue(ThemeRescue.looping(listOf(now.minusSeconds(100), now.minusSeconds(10)), now))
    }

    @Test
    fun unSeulPlantageNeChangeRien() {
        assertFalse(ThemeRescue.looping(listOf(now.minusSeconds(10)), now))
    }

    @Test
    fun desPlantagesAnciensNeComptentPas() {
        assertFalse(ThemeRescue.looping(listOf(now.minusSeconds(3_600), now.minusSeconds(10)), now))
    }
}
