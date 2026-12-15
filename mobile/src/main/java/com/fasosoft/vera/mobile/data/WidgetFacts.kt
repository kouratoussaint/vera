package com.fasosoft.vera.mobile.data

import com.fasosoft.vera.core.sync.PhoneCopy
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.car.CarModels
import com.fasosoft.vera.mobile.car.VeraCar

/**
 * Ce que montrent les widgets (Dev Vera Mobile 0.20, planche MobileWidgetReservoir) : nom court et
 * long de la voiture, kilométrage, carburant, consommation moyenne, échéance la plus pressante, et
 * l'heure des données de Vera. Tout vient de la copie du téléphone, sans liaison.
 */
internal data class WidgetFacts(
    val short: String,
    val long: String,
    val km: Int?,
    val fuel: Int?,
    val per100: Double?,
    val due: Due?,
    val readAt: Long?,
) {
    companion object {
        /** Null tant qu'il n'y a pas de données de Vera sur le téléphone. */
        fun of(copy: PhoneCopy): WidgetFacts? {
            val vehicle = SyncRead.vehicle(copy) ?: return null
            val car = VeraCar.of(vehicle, emptyMap())
            val name = vehicle.name.substringBefore(" ·").trim()
            return WidgetFacts(
                short = CarModels.guess(car.title ?: vehicle.name)?.shown ?: name,
                long = car.title ?: name,
                km = vehicle.odometerKm,
                fuel = SyncRead.engine(copy)?.fuelLevelPercent,
                per100 = FuelStats.average(SyncRead.fills(copy)),
                due = FollowView.dues(SyncRead.tasks(copy), SyncRead.papers(copy), 1).firstOrNull(),
                readAt = copy.readAt,
            )
        }
    }
}
