package com.fasosoft.vera.service

import android.os.SystemClock
import com.fasosoft.vera.feature.assistant.trip.TripCompanion
import com.fasosoft.vera.feature.followup.TrackPoint
import com.fasosoft.vera.feature.followup.TripEntry
import com.fasosoft.vera.feature.followup.TripFuel
import com.fasosoft.vera.feature.followup.TripLog
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

private const val MINUTE_MS = 60_000L
private const val METERS_PER_KM = 1_000.0

/**
 * Note un trajet terminé dans le carnet (v0.19) : départ, durée, distance et carburant (mesuré
 * par l'OBD pendant le trajet, sinon estimé par les pleins). [progress] : le trajet juste avant
 * l'arrivée, pour la distance au mètre près et les litres de l'OBD. v0.60 : [score], la note de
 * conduite du bilan, gardée avec le trajet. v0.62 : [points], les positions choisies par le
 * conducteur (Réglages › Conduite), gardées avec le trajet.
 */
fun recordTrip(
    ended: TripCompanion.Ended,
    progress: TripState?,
    score: Int? = null,
    points: List<TrackPoint> = emptyList(),
): TripEntry? {
    // v0.29 : tous les trajets dès 100 m ; l'heure de départ part du dernier mouvement, même
    // si la fin est constatée bien plus tard (autoradio en veille)
    val km = ended.meters / METERS_PER_KM
    if (km < TripLog.MIN_KM) return null
    val start = LocalDateTime.now().minusMinutes(
        ended.stoppedMs / MINUTE_MS + ended.minutes,
    ).truncatedTo(ChronoUnit.MINUTES)
    val fills = VeraState.followUp.snapshot.value?.followUp?.fuel.orEmpty()
    val fuel = TripFuel.estimate(km.roundToInt(), progress?.liters, fills, start.toLocalDate())
    val entry = TripEntry(
        date = start.toLocalDate(),
        start = start.toLocalTime(),
        minutes = ended.minutes,
        km = km,
        liters = fuel?.liters,
        amount = fuel?.amount,
        score = score,
    )
    VeraState.followUp.addTrip(entry, points)
    return entry
}

/** v0.29 : écran éteint (contact coupé) : le trajet en cours se termine et va au carnet tout de suite. */
fun endTripNow(trip: TripCompanion, points: List<TrackPoint>) {
    trip.finish(SystemClock.elapsedRealtime())
    trip.takeEnded()?.let { recordTrip(it, VeraState.tripState.value, points = points) }
    VeraState.tripState.value = null
}
