package com.fasosoft.vera.feature.followup

/**
 * v0.78 : marque, modèle, année, carrosserie et couleur d'un véhicule du garage. Les valeurs
 * arrivent déjà vérifiées (fiche de Vera ou réglage venu du téléphone) ; null efface.
 */
data class VehicleDescription(
    val make: String? = null,
    val model: String? = null,
    val year: Int? = null,
    val body: String? = null,
    val color: String? = null,
)

val GarageVehicle.description: VehicleDescription get() = VehicleDescription(make, model, year, body, color)

fun Garage.withDescription(id: Int, description: VehicleDescription): Garage = copy(
    vehicles = vehicles.map {
        if (it.id != id) {
            it
        } else {
            it.copy(
                make = description.make,
                model = description.model,
                year = description.year,
                body = description.body,
                color = description.color,
            )
        }
    },
)

/** Change un seul champ du véhicule [id]. */
fun Garage.updateDescription(id: Int, change: (VehicleDescription) -> VehicleDescription): Garage =
    vehicles.firstOrNull { it.id == id }?.let { withDescription(id, change(it.description)) } ?: this
