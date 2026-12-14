package com.fasosoft.vera.phone

import com.fasosoft.vera.core.sync.ChangeStates
import com.fasosoft.vera.core.sync.SettingKeys
import com.fasosoft.vera.core.sync.VehicleLook
import com.fasosoft.vera.feature.followup.VehicleDescription
import com.fasosoft.vera.feature.followup.updateDescription
import com.fasosoft.vera.vehicle.Garages
import java.time.LocalDate
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * v0.78 (demande 2) : marque, modèle, année, carrosserie ou couleur du véhicule actif, venus du
 * téléphone (« Ma voiture »), avec les bornes de la fiche de Vera ; `null` efface. Appliqué à
 * l'arrêt, comme tout changement.
 */
internal object VehicleLookChange {
    fun apply(key: String, value: JsonPrimitive): String? {
        val clear = value is JsonNull
        val tooLate = key == SettingKeys.VEHICLE_YEAR &&
            !clear &&
            VehicleLook.year(value.intOrNull, LocalDate.now().year) == null
        if (!SettingKeys.valid(key, value) || tooLate) return ChangeStates.INVALID
        Garages.update { garage -> garage.updateDescription(garage.activeVehicleId) { set(it, key, value) } }
        return null
    }

    private fun set(it: VehicleDescription, key: String, value: JsonPrimitive): VehicleDescription {
        val text = value.takeIf { v -> v.isString }?.content
        return when (key) {
            SettingKeys.VEHICLE_MAKE -> it.copy(make = VehicleLook.text(text, VehicleLook.MAX_MAKE))
            SettingKeys.VEHICLE_MODEL -> it.copy(model = VehicleLook.text(text, VehicleLook.MAX_MODEL))
            SettingKeys.VEHICLE_YEAR -> it.copy(year = value.takeUnless { v -> v is JsonNull }?.intOrNull)
            SettingKeys.VEHICLE_BODY -> it.copy(body = VehicleLook.body(text))
            else -> it.copy(color = VehicleLook.color(text))
        }
    }
}
