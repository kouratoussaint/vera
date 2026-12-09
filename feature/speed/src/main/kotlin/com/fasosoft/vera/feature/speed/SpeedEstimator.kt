package com.fasosoft.vera.feature.speed

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Donne la vitesse en km/h à partir des positions GPS.
 *
 * La vitesse fournie par le GPS est utilisée en priorité. Certains récepteurs, et la plupart des
 * applis de position fictive utilisées pour les tests, n'en donnent pas : elle est alors calculée
 * à partir de la distance parcourue depuis la position précédente.
 */
class SpeedEstimator {
    private data class Fix(val latitude: Double, val longitude: Double, val timeMillis: Long)

    private var previous: Fix? = null

    fun estimate(latitude: Double, longitude: Double, timeMillis: Long, reportedMetersPerSecond: Float?): Double? {
        val current = Fix(latitude, longitude, timeMillis)
        val before = previous
        previous = current
        return when {
            reportedMetersPerSecond != null -> reportedMetersPerSecond * KMH_PER_MPS
            before == null -> null
            else -> computed(before, current)
        }
    }

    fun reset() {
        previous = null
    }

    private fun computed(from: Fix, to: Fix): Double? {
        val elapsed = to.timeMillis - from.timeMillis
        if (elapsed !in MIN_INTERVAL_MS..MAX_INTERVAL_MS) return null
        val seconds = elapsed / MILLIS_PER_SECOND
        return distanceMeters(from, to) / seconds * KMH_PER_MPS
    }

    private fun distanceMeters(from: Fix, to: Fix): Double {
        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)
        val dLat = lat2 - lat1
        val dLon = Math.toRadians(to.longitude - from.longitude)
        val a = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_M * asin(sqrt(a))
    }

    private companion object {
        const val KMH_PER_MPS = 3.6
        const val EARTH_RADIUS_M = 6_371_000.0
        const val MILLIS_PER_SECOND = 1_000.0
        const val MIN_INTERVAL_MS = 500L
        const val MAX_INTERVAL_MS = 10_000L
    }
}
