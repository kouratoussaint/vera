package com.fasosoft.vera.feature.followup

import org.junit.Assert.assertEquals
import org.junit.Test

class DistanceTrackerTest {
    // À Ouagadougou, 0,001° de latitude ≈ 111 m
    private val lat = 12.3714
    private val lon = -1.5197

    @Test
    fun `counts distance while driving`() {
        val tracker = DistanceTracker()
        assertEquals(0.0, tracker.onFix(lat, lon, 0, 40.0), 0.0)
        assertEquals(111.2, tracker.onFix(lat + 0.001, lon, 10_000, 40.0), 0.5)
    }

    @Test
    fun `ignores drift when stopped`() {
        val tracker = DistanceTracker()
        tracker.onFix(lat, lon, 0, 0.0)
        assertEquals(0.0, tracker.onFix(lat + 0.0001, lon, 1_000, 2.0), 0.0)
        assertEquals(0.0, tracker.onFix(lat + 0.0002, lon, 2_000, null), 0.0)
    }

    @Test
    fun `ignores gaps and impossible jumps`() {
        val tracker = DistanceTracker()
        tracker.onFix(lat, lon, 0, 50.0)
        assertEquals(0.0, tracker.onFix(lat + 0.001, lon, 60_000, 50.0), 0.0)
        assertEquals(0.0, tracker.onFix(lat + 0.01, lon, 61_000, 50.0), 0.0)
        tracker.reset()
        assertEquals(0.0, tracker.onFix(lat, lon, 62_000, 50.0), 0.0)
    }
}
