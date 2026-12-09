package com.fasosoft.vera.data

import android.content.Context
import androidx.core.content.edit
import com.fasosoft.vera.feature.followup.Garage

/** Véhicules et conducteurs (F19), gardés sur l'appareil. */
class GarageStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Premier lancement de la v0.12 : le garage reprend le prénom déjà saisi. */
    fun load(vehicleName: String, legacyFirstName: String): Garage =
        Garage.fromJson(prefs.getString(KEY, null)) ?: Garage.initial(vehicleName, legacyFirstName).also(::save)

    fun save(garage: Garage) = prefs.edit { putString(KEY, garage.toJson()) }

    private companion object {
        const val FILE = "vera_garage"
        const val KEY = "garage"
    }
}

/**
 * Fichiers propres à chaque véhicule et à chaque conducteur. Le premier garde les noms des
 * versions précédentes ([Garage.suffix]).
 */
object GarageFiles {
    private const val DATABASE = "vera-suivi"
    private const val ODOMETER = "vera_odometer"
    private const val VEHICLE = "vera_vehicle"
    private const val SPEED = "vera_speed"

    fun database(vehicleId: Int) = DATABASE + Garage.suffix(vehicleId).replace('_', '-') + ".db"

    fun odometer(vehicleId: Int) = ODOMETER + Garage.suffix(vehicleId)

    fun vehicle(vehicleId: Int) = VEHICLE + Garage.suffix(vehicleId)

    fun speed(driverId: Int) = SPEED + Garage.suffix(driverId)

    /** Efface le carnet, le compteur et la fiche d'un véhicule retiré du garage (base déjà fermée). */
    fun deleteVehicle(context: Context, vehicleId: Int) {
        context.deleteDatabase(database(vehicleId))
        context.deleteSharedPreferences(odometer(vehicleId))
        context.deleteSharedPreferences(vehicle(vehicleId))
    }

    fun deleteDriver(context: Context, driverId: Int) {
        context.deleteSharedPreferences(speed(driverId))
    }
}
