package com.fasosoft.vera.feature.followup

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Un véhicule du garage ; [vin] le reconnaît quand le boîtier OBD est branché. v0.78 : marque,
 * modèle, année, carrosserie et couleur, facultatifs (vides pour un garage d'avant).
 */
@Serializable
data class GarageVehicle(
    val id: Int,
    val name: String,
    val vin: String? = null,
    val make: String? = null,
    val model: String? = null,
    val year: Int? = null,
    val body: String? = null,
    val color: String? = null,
)

/** Un conducteur : son prénom (vide s'il ne l'a pas donné) et ses propres seuils de vitesse. */
@Serializable
data class Driver(val id: Int, val firstName: String = "")

/**
 * Véhicules et conducteurs (F19). Chaque véhicule a son carnet, son compteur et sa fiche ;
 * chaque conducteur a son prénom et ses seuils de vitesse. Le premier véhicule et le premier
 * conducteur (identifiant [FIRST_ID]) reprennent les données des versions précédentes.
 */
@Serializable
data class Garage(
    val vehicles: List<GarageVehicle>,
    val drivers: List<Driver>,
    val activeVehicleId: Int = FIRST_ID,
    val activeDriverId: Int = FIRST_ID,
) {
    init {
        require(vehicles.isNotEmpty() && drivers.isNotEmpty()) { "Il faut au moins un véhicule et un conducteur" }
        require(vehicles.map { it.id }.toSet().size == vehicles.size) { "Identifiants de véhicule en double" }
        require(drivers.map { it.id }.toSet().size == drivers.size) { "Identifiants de conducteur en double" }
        require(vehicles.any { it.id == activeVehicleId }) { "Véhicule actif inconnu : $activeVehicleId" }
        require(drivers.any { it.id == activeDriverId }) { "Conducteur actif inconnu : $activeDriverId" }
    }

    val vehicle: GarageVehicle get() = vehicles.first { it.id == activeVehicleId }

    val driver: Driver get() = drivers.first { it.id == activeDriverId }

    val canAddVehicle: Boolean get() = vehicles.size < MAX_VEHICLES

    val canAddDriver: Boolean get() = drivers.size < MAX_DRIVERS

    /** Ajoute un véhicule et le choisit : c'est celui qu'on s'apprête à renseigner. */
    fun addVehicle(name: String): Garage {
        if (!canAddVehicle) return this
        val id = vehicles.maxOf { it.id } + 1
        return copy(vehicles = vehicles + GarageVehicle(id, clean(name)), activeVehicleId = id)
    }

    fun renameVehicle(id: Int, name: String): Garage = clean(name).takeIf { it.isNotEmpty() }
        ?.let { value -> copy(vehicles = vehicles.map { if (it.id == id) it.copy(name = value) else it }) }
        ?: this

    /** Retire un véhicule ; le dernier reste. Si c'était le véhicule actif, le premier restant le remplace. */
    fun removeVehicle(id: Int): Garage {
        if (vehicles.size == 1 || vehicles.none { it.id == id }) return this
        val remaining = vehicles.filterNot { it.id == id }
        val active = if (activeVehicleId == id) remaining.first().id else activeVehicleId
        return copy(vehicles = remaining, activeVehicleId = active)
    }

    fun selectVehicle(id: Int): Garage = if (vehicles.any { it.id == id }) copy(activeVehicleId = id) else this

    fun nextVehicle(): Garage = copy(activeVehicleId = vehicles.after(activeVehicleId) { it.id }.id)

    /** Note le VIN lu par l'OBD : un VIN n'appartient qu'à un seul véhicule. */
    fun withVin(id: Int, vin: String?): Garage {
        val value = vin?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
        return copy(
            vehicles = vehicles.map {
                when {
                    it.id == id -> it.copy(vin = value)
                    value != null && it.vin == value -> it.copy(vin = null)
                    else -> it
                }
            },
        )
    }

    /** Véhicule du garage qui porte ce VIN, s'il y en a un. */
    fun vehicleForVin(vin: String?): GarageVehicle? {
        val value = vin?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } ?: return null
        return vehicles.firstOrNull { it.vin == value }
    }

    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        const val FIRST_ID = 1
        const val MAX_VEHICLES = 5
        const val MAX_DRIVERS = 5
        const val MAX_NAME_LENGTH = 24
        private val json = Json { ignoreUnknownKeys = true }

        /** Garage de départ : reprend le prénom déjà saisi dans les versions précédentes. */
        fun initial(vehicleName: String, firstName: String) =
            Garage(listOf(GarageVehicle(FIRST_ID, clean(vehicleName))), listOf(Driver(FIRST_ID, clean(firstName))))

        fun fromJson(text: String?): Garage? = text?.let { runCatching { json.decodeFromString(serializer(), it) } }
            ?.getOrNull()

        /**
         * Suffixe des fichiers d'un véhicule ou d'un conducteur. Le premier garde les noms
         * d'origine : une mise à jour depuis une version sans garage ne perd rien.
         */
        fun suffix(id: Int): String = if (id == FIRST_ID) "" else "_$id"

        internal fun clean(name: String) = name.trim().replace(Regex("\\s+"), " ").take(MAX_NAME_LENGTH)
    }
}

// --- Conducteurs (F19) ---

/** Ajoute un conducteur et le choisit. */
fun Garage.addDriver(firstName: String): Garage {
    if (!canAddDriver) return this
    val id = drivers.maxOf { it.id } + 1
    return copy(drivers = drivers + Driver(id, Garage.clean(firstName)), activeDriverId = id)
}

/** Le prénom peut rester vide : Vera salue alors sans prénom. */
fun Garage.renameDriver(id: Int, firstName: String): Garage =
    copy(drivers = drivers.map { if (it.id == id) it.copy(firstName = Garage.clean(firstName)) else it })

fun Garage.removeDriver(id: Int): Garage {
    if (drivers.size == 1 || drivers.none { it.id == id }) return this
    val remaining = drivers.filterNot { it.id == id }
    val active = if (activeDriverId == id) remaining.first().id else activeDriverId
    return copy(drivers = remaining, activeDriverId = active)
}

fun Garage.selectDriver(id: Int): Garage = if (drivers.any { it.id == id }) copy(activeDriverId = id) else this

fun Garage.nextDriver(): Garage = copy(activeDriverId = drivers.after(activeDriverId) { it.id }.id)

private fun <T> List<T>.after(id: Int, idOf: (T) -> Int): T {
    val index = indexOfFirst { idOf(it) == id }
    return this[(index + 1) % size]
}
