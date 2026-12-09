package com.fasosoft.vera.feature.speed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeedEstimatorTest {
    private val estimator = SpeedEstimator()

    // 0,001° de latitude ≈ 111,2 m
    private val lat = 12.3714
    private val lon = -1.5197

    @Test
    fun `vitesse fournie par le GPS utilisee en priorite`() {
        assertEquals(90.0, estimator.estimate(lat, lon, 0, 25f)!!, 0.01)
    }

    @Test
    fun `vitesse calculee sans vitesse GPS`() {
        assertNull(estimator.estimate(lat, lon, 0, null))
        val kmh = estimator.estimate(lat + 0.001, lon, 4_000, null)!!
        assertEquals(100.1, kmh, 0.5) // 111,2 m en 4 s
    }

    @Test
    fun `intervalle trop court ou trop long ignore`() {
        estimator.estimate(lat, lon, 0, null)
        assertNull(estimator.estimate(lat + 0.001, lon, 200, null))
        assertNull(estimator.estimate(lat + 0.002, lon, 20_000, null))
    }

    @Test
    fun `reset oublie la position precedente`() {
        estimator.estimate(lat, lon, 0, null)
        estimator.reset()
        assertNull(estimator.estimate(lat + 0.001, lon, 2_000, null))
    }
}
