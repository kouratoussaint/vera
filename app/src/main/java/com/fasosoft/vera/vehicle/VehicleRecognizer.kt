package com.fasosoft.vera.vehicle

import android.content.Context
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.feature.obd.ObdClient
import com.fasosoft.vera.support.DiagnosticLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reconnaît la voiture branchée parmi celles du garage (F19), d'après son VIN. */
object VehicleRecognizer {
    /**
     * Passe au carnet de la voiture reconnue. Renvoie faux pour une voiture inconnue alors que
     * le véhicule actif a déjà un VIN : sa fiche et son compteur ne doivent pas être écrasés.
     * À appeler hors du fil principal.
     */
    suspend fun recognize(client: ObdClient, context: Context, say: suspend (String) -> Unit): Boolean {
        val garage = Garages.garage.value
        if (garage.vehicles.none { it.vin != null }) return true
        val owner = client.vin()?.let(garage::vehicleForVin)
        return when {
            owner == null && garage.vehicle.vin != null -> {
                DiagnosticLog.info(Area.OBD, "Voiture inconnue du garage")
                say(context.getString(R.string.garage_unknown_car))
                false
            }
            owner != null && owner.id != garage.activeVehicleId -> {
                withContext(Dispatchers.Main) { Garages.update { it.selectVehicle(owner.id) } }
                DiagnosticLog.info(Area.OBD, "Voiture reconnue : véhicule ${owner.id}")
                say(context.getString(R.string.garage_car_recognized, owner.name))
                true
            }
            else -> true
        }
    }
}
