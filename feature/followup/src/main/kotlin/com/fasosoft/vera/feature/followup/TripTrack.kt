package com.fasosoft.vera.feature.followup

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Positions gardées avec les trajets (v0.62, choix du conducteur) : rien, le départ et l'arrivée,
 * ou le tracé complet. Elles restent sur l'autoradio (et dans la sauvegarde chiffrée) jusqu'à ce
 * que le conducteur les efface.
 */
enum class TripPlaces { OFF, ENDS, TRACK }

/** Une position d'un trajet, en degrés. */
data class TrackPoint(val latitude: Double, val longitude: Double)

/**
 * Note les positions du trajet en cours selon [TripPlaces] : le premier et le dernier point pour
 * [TripPlaces.ENDS] ; pour [TripPlaces.TRACK], un point tous les [STEP_METERS] mètres au moins, au
 * plus [MAX_POINTS], et toujours le dernier. Sans Android ; tout reste en mémoire jusqu'à [take].
 */
class TrackRecorder {
    private val points = mutableListOf<TrackPoint>()
    private var last: TrackPoint? = null

    /** Une position reçue pendant que la voiture roule. */
    fun onMoving(point: TrackPoint, mode: TripPlaces) {
        last = point
        when (mode) {
            TripPlaces.OFF -> Unit
            TripPlaces.ENDS -> if (points.isEmpty()) points += point
            TripPlaces.TRACK -> {
                val previous = points.lastOrNull()
                val far = previous == null || meters(previous, point) >= STEP_METERS
                if (far && points.size < MAX_POINTS) points += point
            }
        }
    }

    /** Positions du trajet qui vient de finir (départ … arrivée), puis tout repart à zéro. */
    fun take(mode: TripPlaces): List<TrackPoint> {
        val end = last
        val kept = if (mode == TripPlaces.OFF || points.isEmpty() || end == null) {
            emptyList()
        } else if (points.last() == end) {
            points.toList()
        } else {
            points + end
        }
        points.clear()
        last = null
        return kept
    }

    companion object {
        const val STEP_METERS = 50.0
        const val MAX_POINTS = 5_000
        private const val EARTH_METERS = 6_371_000.0
        internal const val HALF_TURN_DEGREES = 180.0

        /** Distance à vol d'oiseau, en mètres. */
        fun meters(a: TrackPoint, b: TrackPoint): Double {
            val lat1 = a.latitude.rad()
            val lat2 = b.latitude.rad()
            val dLat = lat2 - lat1
            val dLon = (b.longitude - a.longitude).rad()
            val h = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
            return 2 * EARTH_METERS * asin(sqrt(h.coerceIn(0.0, 1.0)))
        }

        private fun Double.rad() = this * PI / HALF_TURN_DEGREES
    }
}

/**
 * Tracé d'un trajet à l'échelle d'un rectangle de [width] × [height] (v0.62), sans fond de
 * carte : projection plate corrigée de la latitude, nord en haut, proportions gardées, centré.
 */
object TrackShape {
    fun project(points: List<TrackPoint>, width: Float, height: Float, margin: Float): List<Pair<Float, Float>> {
        if (points.isEmpty()) return emptyList()
        val scaleX = cos(points.map { it.latitude }.average() * PI / TrackRecorder.HALF_TURN_DEGREES)
        val xs = points.map { it.longitude * scaleX }
        val ys = points.map { it.latitude }
        val spanX = (xs.max() - xs.min()).coerceAtLeast(MIN_SPAN)
        val spanY = (ys.max() - ys.min()).coerceAtLeast(MIN_SPAN)
        val scale = minOf((width - 2 * margin) / spanX, (height - 2 * margin) / spanY)
        val offsetX = (width - spanX * scale) / 2
        val offsetY = (height - spanY * scale) / 2
        val centerX = (spanX - (xs.max() - xs.min())) / 2
        val centerY = (spanY - (ys.max() - ys.min())) / 2
        return xs.indices.map { i ->
            val x = offsetX + (xs[i] - xs.min() + centerX) * scale
            val y = offsetY + (ys.max() - ys[i] + centerY) * scale
            x.toFloat() to y.toFloat()
        }
    }

    private const val MIN_SPAN = 1e-6
}
