package com.fasosoft.vera.service

import com.fasosoft.vera.data.followup.FollowUpRepository
import com.fasosoft.vera.data.followup.addDistance
import com.fasosoft.vera.data.followup.flush
import com.fasosoft.vera.feature.assistant.pro.EcoDriving
import com.fasosoft.vera.feature.assistant.trip.TripCompanion
import com.fasosoft.vera.feature.followup.DistanceTracker
import com.fasosoft.vera.feature.followup.TrackPoint
import com.fasosoft.vera.feature.followup.TrackRecorder
import com.fasosoft.vera.feature.followup.TripPlaces
import com.fasosoft.vera.feature.speed.SpeedEstimator

/**
 * Fait avancer le compteur estimé et le trajet en cours avec la distance GPS, suit l'éco-conduite
 * (F23), puis passe chaque position à [next] (l'alerte de vitesse). v0.62 : en roulant, la
 * position va aussi à [track], qui garde ce que le conducteur a choisi (rien, départ et arrivée,
 * ou tracé).
 */
class OdometerTracker(
    private val repository: FollowUpRepository,
    private val trip: TripCompanion,
    private val eco: EcoDriving,
    private val next: GpsSpeedSource.Listener,
    private val track: TrackFeed? = null,
) : GpsSpeedSource.Listener {
    private val estimator = SpeedEstimator()
    private val tracker = DistanceTracker()

    override fun onFix(latitude: Double, longitude: Double, elapsedMillis: Long, reportedMetersPerSecond: Float?) {
        val speedKmh = estimator.estimate(latitude, longitude, elapsedMillis, reportedMetersPerSecond)
        val meters = tracker.onFix(latitude, longitude, elapsedMillis, speedKmh)
        speedKmh?.let { eco.onSpeed(it, elapsedMillis) }
        if (meters > 0) {
            repository.addDistance(meters)
            trip.onMoved(meters)
            track?.moving(latitude, longitude)
        }
        next.onFix(latitude, longitude, elapsedMillis, reportedMetersPerSecond)
    }

    override fun onSignalLost(providerEnabled: Boolean) {
        estimator.reset()
        tracker.reset()
        eco.onSignalLost()
        repository.flush()
        next.onSignalLost(providerEnabled)
    }
}

/** v0.62 : relie les positions du GPS au [TrackRecorder] selon le choix du moment. */
class TrackFeed(private val recorder: TrackRecorder, private val mode: () -> TripPlaces) {
    fun moving(latitude: Double, longitude: Double) = recorder.onMoving(TrackPoint(latitude, longitude), mode())
}
