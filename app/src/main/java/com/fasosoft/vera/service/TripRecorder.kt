package com.fasosoft.vera.service

import com.fasosoft.vera.feature.assistant.trip.TripCompanion
import com.fasosoft.vera.feature.followup.TripEntry
import com.fasosoft.vera.feature.followup.TripFuel
import com.fasosoft.vera.feature.followup.TripLog
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

private const val MINUTE_MS = 60_000L

/**
 * Note un trajet terminé dans le carnet (v0.19) : départ, durée, distance et carburant (mesuré
 * par l'OBD pendant le trajet, sinon estimé par les pleins). [progress] : le trajet juste avant
 * l'arrivée, pour la distance au mètre près et les litres de l'OBD. Aucune position.
 */
fun recordTrip(arrived: TripCompanion.Event.Arrived, progress: TripState?) {
    val km = progress?.km ?: arrived.km.toDouble()
    if (km < TripLog.MIN_KM) return
    val stopMinutes = TripCompanion.ARRIVAL_STOP_MS / MINUTE_MS
    val start = LocalDateTime.now().minusMinutes(stopMinutes + arrived.minutes).truncatedTo(ChronoUnit.MINUTES)
    val fills = VeraState.followUp.snapshot.value?.followUp?.fuel.orEmpty()
    val fuel = TripFuel.estimate(km.roundToInt(), progress?.liters, fills, start.toLocalDate())
    VeraState.followUp.addTrip(
        TripEntry(
            date = start.toLocalDate(),
            start = start.toLocalTime(),
            minutes = arrived.minutes,
            km = km,
            liters = fuel?.liters,
            amount = fuel?.amount,
        ),
    )
}
