package com.fasosoft.vera.data.followup

import com.fasosoft.vera.core.sync.DoneData
import com.fasosoft.vera.core.sync.DoneHistory
import com.fasosoft.vera.feature.followup.FuelFill
import com.fasosoft.vera.feature.followup.TripEntry
import java.time.LocalDate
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

/** v0.82 (demande 4) : fois où chaque entretien du véhicule actif a été fait, pour le téléphone. */
suspend fun FollowUpRepository.doneHistory(): Map<String, List<DoneData>> = DoneHistory.byTask(
    store.dao.allLog().map { it.taskId to DoneData(LocalDate.ofEpochDay(it.day).toString(), it.km) },
)
