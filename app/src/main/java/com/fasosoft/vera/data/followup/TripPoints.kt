package com.fasosoft.vera.data.followup

import com.fasosoft.vera.feature.followup.TrackPoint

/* v0.62 : positions des trajets du véhicule actif, gardées jusqu'à ce que le conducteur les efface. */

/** Positions d'un trajet, du départ à l'arrivée. */
suspend fun FollowUpRepository.points(tripId: Long): List<TrackPoint> =
    store.pointDao.points(tripId).map { TrackPoint(it.latitude, it.longitude) }

/** Nombre de positions gardées (trajets effacés exclus). */
suspend fun FollowUpRepository.pointCount(): Int {
    store.pointDao.deleteOrphanPoints()
    return store.pointDao.pointCount()
}

suspend fun FollowUpRepository.deletePoints(tripId: Long) = store.pointDao.deletePoints(tripId)

suspend fun FollowUpRepository.deleteAllPoints() = store.pointDao.deleteAllPoints()
