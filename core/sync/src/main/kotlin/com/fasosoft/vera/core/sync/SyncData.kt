package com.fasosoft.vera.core.sync

import kotlinx.serialization.Serializable

/**
 * Données de Vera copiées sur le téléphone (protocole 3, ADR 0043), section par section. Les dates
 * sont au format ISO (`2026-12-12`), les heures `HH:mm`. Vera fait foi : le téléphone ne fait que lire
 * ces copies. Identifiants des éléments : voir [SyncSections].
 */
@Serializable
data class VehicleData(
    val vehicleId: Int,
    val name: String,
    val driver: String,
    val odometerKm: Int? = null,
    val odometerDate: String? = null,
    val vehicles: List<String> = emptyList(),
    val drivers: List<String> = emptyList(),
    // v0.78 (demande 2) : du véhicule actif, facultatifs ; un ancien téléphone les ignore
    val make: String? = null,
    val model: String? = null,
    val year: Int? = null,
    /** Une valeur de [VehicleLook.BODIES], ou null (deviner d'après le modèle). */
    val body: String? = null,
    /** Une valeur de [VehicleLook.COLORS], ou null. */
    val color: String? = null,
)

/** Un entretien, avec ce que Vera en calcule (reste, urgence `UNKNOWN`/`OK`/`SOON`/`DUE`, usure). */
@Serializable
data class TaskData(
    val id: String,
    val name: String,
    val intervalKm: Int? = null,
    val intervalMonths: Int? = null,
    val lastKm: Int? = null,
    val lastDate: String? = null,
    val dueKm: Int? = null,
    val dueDate: String? = null,
    val remainingKm: Int? = null,
    val remainingDays: Long? = null,
    val urgency: String = "UNKNOWN",
    val wear: Double? = null,
    /**
     * Vera 0.82 (demande 4) : les fois où l'entretien a été fait, de la plus récente à la plus
     * ancienne, [DoneHistory.MAX] au plus ; vide pour une Vera plus ancienne.
     */
    val history: List<DoneData> = emptyList(),
)

/** Vera 0.82 (demande 4) : une fois où un entretien a été fait : date ISO et kilométrage s'il est connu. */
@Serializable
data class DoneData(val date: String, val km: Int? = null)

/** Un papier (assurance, visite technique…) et son échéance. */
@Serializable
data class PaperData(
    val id: String,
    val name: String,
    val dueDate: String? = null,
    val remainingDays: Long? = null,
    val urgency: String = "UNKNOWN",
)

/** Contrôles de la semaine : dernière fois, dus ou non, points à régler. */
@Serializable
data class ChecksData(val lastDone: String? = null, val due: Boolean = true, val problems: List<String> = emptyList())

@Serializable
data class FillData(
    val id: Long,
    val date: String,
    val km: Int,
    val liters: Double,
    val amount: Int? = null,
    val full: Boolean = true,
)

/**
 * Un trajet du carnet. [points] : positions seulement si le conducteur l'autorise sur Vera **et** sur
 * le téléphone, en latitude et longitude alternées, en cent-millièmes de degré (`[1234567, -152345, …]`).
 */
@Serializable
data class TripData(
    val id: Long,
    val date: String,
    val start: String,
    val minutes: Int,
    val km: Double,
    val liters: Double? = null,
    val amount: Int? = null,
    val purpose: String? = null,
    val score: Int? = null,
    val points: List<Int>? = null,
)

/** Dernières mesures du boîtier OBD et codes défaut. */
@Serializable
data class EngineData(
    val connected: Boolean = false,
    val coolantC: Int? = null,
    val rpm: Int? = null,
    val speedKmh: Int? = null,
    val voltage: Double? = null,
    val loadPercent: Int? = null,
    val fuelLevelPercent: Int? = null,
    val ambientC: Int? = null,
    val intakeC: Int? = null,
    val codes: List<String>? = null,
    val milOn: Boolean = false,
)

/** Dernier état de la clim lu sur le boîtier CAN (lecture seule) ; [outlets] : `FACE`, `FEET`, `WINDSHIELD`. */
@Serializable
data class AirData(
    val available: Boolean = false,
    val on: Boolean? = null,
    val ac: Boolean? = null,
    val recycle: Boolean? = null,
    val auto: Boolean? = null,
    val fan: Int? = null,
    val temperatureC: Double? = null,
    val low: Boolean = false,
    val high: Boolean = false,
    val frontDefrost: Boolean? = null,
    val rearDefrost: Boolean? = null,
    val outlets: List<String> = emptyList(),
)

@Serializable
data class ProfileData(val id: String, val name: String, val limitKmh: Int, val alarmSeconds: Int? = null)

@Serializable
data class SpeedData(
    val enabled: Boolean = true,
    val activeProfileId: String,
    val profiles: List<ProfileData>,
    val toleranceKmh: Int,
    val delaySeconds: Int,
    val reminderSeconds: Int,
)

/** Réglages de la liste blanche, en lecture : thème, alerte de vitesse, annonces, accueil Synapse. */
@Serializable
data class SettingsData(
    val theme: String,
    val speed: SpeedData,
    val announcements: Map<String, Boolean> = emptyMap(),
    val freeLayout: String? = null,
)

/** Noms des sections et des éléments uniques. */
object SyncSections {
    const val VEHICLE = "vehicle"
    const val FOLLOWUP = "followup"
    const val FUEL = "fuel"
    const val TRIPS = "trips"
    const val ENGINE = "engine"
    const val AIR = "air"
    const val SETTINGS = "settings"

    /** Toutes les sections, dans l'ordre d'envoi. */
    val ALL = listOf(VEHICLE, FOLLOWUP, FUEL, TRIPS, ENGINE, AIR, SETTINGS)

    /** Préfixes des identifiants de la section `followup` ; `checks` est unique. */
    const val TASK = "task:"
    const val PAPER = "paper:"
    const val CHECKS = "checks"
    const val FILL = "fill:"
    const val TRIP = "trip:"
}
