package com.fasosoft.vera.data.followup

import com.fasosoft.vera.feature.followup.FuelFill
import com.fasosoft.vera.feature.followup.TripEntry
import kotlinx.coroutines.launch

/** v0.44 : plein modifié à l'écran Carburant, ou remis après « Annuler ». */
fun FollowUpRepository.saveFuel(fill: FuelFill) {
    val fuelDao = store.fuelDao
    scope.launch {
        fuelDao.upsert(FuelRow(fill.id, fill.date.toEpochDay(), fill.km, fill.liters, fill.amount, fill.full))
    }
}

/** v0.44 : trajet remis au carnet après « Annuler ». */
fun FollowUpRepository.restoreTrip(trip: TripEntry) {
    val tripDao = store.tripDao
    scope.launch { tripDao.upsert(trip.toRow()) }
}
