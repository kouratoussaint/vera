package com.fasosoft.vera.feature.followup

import java.net.URLEncoder
import java.util.Locale

/**
 * v0.77 : « Voir sur Maps » du carnet. Lien Google Maps (« Maps URLs », `api=1`) qui trace un
 * itinéraire en voiture du départ à l'arrivée du trajet, en passant par au plus [MAX_WAYPOINTS]
 * points du tracé répartis le long du trajet : Maps recalcule la route par ces points, ce n'est
 * pas le tracé exact. Un seul point : le lieu sur la carte. Sans Android.
 */
object TripRoute {
    /** Google Maps accepte jusqu'à 9 étapes ; 8 laissent de la marge. */
    const val MAX_WAYPOINTS = 8

    fun mapsUrl(points: List<TrackPoint>): String? = when (points.size) {
        0 -> null
        1 -> "https://www.google.com/maps/search/?api=1&query=${encode(at(points.first()))}"
        else -> buildString {
            append("https://www.google.com/maps/dir/?api=1")
            append("&origin=").append(encode(at(points.first())))
            append("&destination=").append(encode(at(points.last())))
            val inner = waypoints(points)
            if (inner.isNotEmpty()) append("&waypoints=").append(encode(inner.joinToString("|") { at(it) }))
            append("&travelmode=driving")
        }
    }

    /** Points intermédiaires répartis régulièrement, sans le départ ni l'arrivée. */
    fun waypoints(points: List<TrackPoint>): List<TrackPoint> {
        val inner = points.drop(1).dropLast(1)
        if (inner.size <= MAX_WAYPOINTS) return inner
        return (1..MAX_WAYPOINTS).map { k -> inner[k * (inner.size + 1) / (MAX_WAYPOINTS + 1) - 1] }
    }

    private fun at(point: TrackPoint) = String.format(Locale.ROOT, "%.5f,%.5f", point.latitude, point.longitude)

    private fun encode(text: String) = URLEncoder.encode(text, "UTF-8")
}
