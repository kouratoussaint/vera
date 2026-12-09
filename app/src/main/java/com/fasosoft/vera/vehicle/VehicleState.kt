package com.fasosoft.vera.vehicle

import android.content.Context
import androidx.core.content.edit
import com.fasosoft.vera.data.GarageFiles
import com.fasosoft.vera.feature.followup.Garage
import com.fasosoft.vera.feature.obd.VehicleSheet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fiche du véhicule actif (F15) : gardée sur l'appareil, partagée entre le service et les
 * écrans. Chaque véhicule du garage a la sienne (F19).
 */
object VehicleState {
    private val sheet = MutableStateFlow<VehicleSheet?>(null)
    private lateinit var appContext: Context
    private var vehicleId = Garage.FIRST_ID

    /** Durée de la dernière lecture de la fiche par l'OBD, en secondes (critère de la v1.1). */
    @Volatile
    var readSeconds: Int? = null

    /** `null` tant que la fiche n'a été ni lue par l'OBD ni importée. */
    val vehicle: StateFlow<VehicleSheet?> = sheet.asStateFlow()

    fun init(context: Context, activeVehicleId: Int) {
        appContext = context.applicationContext
        switchTo(activeVehicleId)
    }

    fun switchTo(id: Int) {
        vehicleId = id
        sheet.value = prefs().getString(KEY, null)?.let(VehicleSheet::fromJson)
    }

    /** Fiche lue par l'OBD ou importée ; son VIN fera reconnaître la voiture au prochain branchement. */
    fun update(value: VehicleSheet) {
        prefs().edit { putString(KEY, value.toJson()) }
        sheet.value = value
        Garages.update { it.withVin(vehicleId, value.vin) }
    }

    private fun prefs() = appContext.getSharedPreferences(GarageFiles.vehicle(vehicleId), Context.MODE_PRIVATE)

    private const val KEY = "sheet"
}
