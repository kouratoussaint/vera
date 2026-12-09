package com.fasosoft.vera.vehicle

import android.content.Context
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.data.GarageFiles
import com.fasosoft.vera.data.GarageStore
import com.fasosoft.vera.feature.followup.Garage
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.support.DiagnosticLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Véhicules et conducteurs (F19), partagés entre le service et les écrans. Changer de véhicule
 * change le carnet, le compteur et la fiche ; changer de conducteur change le prénom et les
 * seuils de vitesse ([VeraState] suit le conducteur actif).
 */
object Garages {
    private lateinit var appContext: Context
    private lateinit var store: GarageStore
    private val state = MutableStateFlow(Garage.initial("", ""))

    val garage: StateFlow<Garage> = state.asStateFlow()

    /** Prénom du conducteur actif (vide s'il ne l'a pas donné). */
    val firstName: String get() = state.value.driver.firstName

    /** Lit le garage ; au premier lancement de la v0.12, il reprend le prénom déjà saisi. */
    fun init(context: Context, legacyFirstName: String): Garage {
        appContext = context.applicationContext
        store = GarageStore(context)
        state.value = store.load(context.getString(R.string.garage_default_vehicle), legacyFirstName)
        return state.value
    }

    /** Modifie le garage depuis l'écran ou à la voix ; efface les fichiers de ce qui est retiré. */
    fun update(transform: (Garage) -> Garage) {
        val before = state.value
        val after = transform(before)
        if (after == before) return
        store.save(after)
        state.value = after
        val removed = before.vehicles.map { it.id } - after.vehicles.map { it.id }.toSet()
        if (after.activeVehicleId != before.activeVehicleId) {
            DiagnosticLog.info(Area.SUIVI, "Véhicule actif : ${after.activeVehicleId}")
            VehicleState.switchTo(after.activeVehicleId)
            // La base de l'ancien véhicule n'est effacée qu'une fois fermée
            VeraState.followUp.switchTo(after.activeVehicleId) { closed ->
                if (closed in removed) GarageFiles.deleteVehicle(appContext, closed)
            }
        }
        removed.filter { it != before.activeVehicleId }.forEach { GarageFiles.deleteVehicle(appContext, it) }
        if (after.activeDriverId != before.activeDriverId) {
            DiagnosticLog.info(Area.SUIVI, "Conducteur actif : ${after.activeDriverId}")
        }
        (before.drivers.map { it.id } - after.drivers.map { it.id }.toSet())
            .forEach { GarageFiles.deleteDriver(appContext, it) }
    }

    /** Prénoms, noms de véhicules et VIN, à masquer dans le rapport de diagnostic. */
    fun names(): List<String> = state.value.let { garage ->
        garage.drivers.map { it.firstName } + garage.vehicles.flatMap { listOfNotNull(it.name, it.vin) }
    }.filter { it.isNotBlank() }
}
