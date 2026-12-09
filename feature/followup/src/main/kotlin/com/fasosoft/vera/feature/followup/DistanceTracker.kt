package com.fasosoft.vera.feature.followup

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mesure la distance parcourue à partir des positions GPS, pour faire avancer le compteur estimé.
 *
 * Écarte ce qui ressemble à du bruit : voiture à l'arrêt (le GPS « dérive » de quelques mètres),
 * positions trop espacées dans le temps (tunnel, signal perdu) et sauts impossibles.
 */
class DistanceTracker {
    private data class Fix(val latitude: Double, val longitude: Double, val timeMillis: Long)

    private var previous: Fix? = null

    /** Renvoie les mètres parcourus depuis la position précédente, 0 si elle n'est pas fiable. */
    fun onFix(latitude: Double, longitude: Double, timeMillis: Long, speedKmh: Double?): Double {
        val current = Fix(latitude, longitude, timeMillis)
        val before = previous
        previous = current
        val elapsed = before?.let { current.timeMillis - it.timeMillis } ?: 0L
        val moving = before != null && speedKmh != null && speedKmh >= MIN_SPEED_KMH
        if (!moving || elapsed !in MIN_INTERVAL_MS..MAX_INTERVAL_MS) return 0.0
        val meters = distanceMeters(checkNotNull(before), current)
        return if (meters <= MAX_SPEED_MPS * elapsed / MILLIS_PER_SECOND) meters else 0.0
    }

    fun reset() {
        previous = null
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
        const val MIN_SPEED_KMH = 5.0
        const val MIN_INTERVAL_MS = 500L
        const val MAX_INTERVAL_MS = 10_000L

        /** 250 km/h : au-delà, la position est fausse. */
        const val MAX_SPEED_MPS = 70.0
        const val MILLIS_PER_SECOND = 1_000.0
        const val EARTH_RADIUS_M = 6_371_000.0
    }
}
