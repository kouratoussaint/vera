package com.fasosoft.vera.feature.followup

import java.time.LocalDate

/** Un entretien périodique : se refait tous les [intervalKm] kilomètres ou tous les [intervalMonths] mois. */
data class MaintenanceTask(
    val id: String,
    val name: String,
    val spoken: String,
    val intervalKm: Int? = null,
    val intervalMonths: Int? = null,
    val lastKm: Int? = null,
    val lastDate: LocalDate? = null,
) {
    /** Kilométrage du prochain entretien, connu si la dernière fois et l'intervalle le sont. */
    val dueKm: Int? get() = if (lastKm != null && intervalKm != null) lastKm + intervalKm else null

    /** Date du prochain entretien, connue si la dernière fois et l'intervalle le sont. */
    val dueDate: LocalDate? get() = if (lastDate != null && intervalMonths != null) {
        lastDate.plusMonths(intervalMonths.toLong())
    } else {
        null
    }

    /** Note l'entretien comme fait le [date], au kilométrage [km] (`null` s'il est inconnu). */
    fun doneAt(km: Int?, date: LocalDate) = copy(lastKm = km, lastDate = date)
}

/** Une échéance administrative (assurance, visite technique) : une date limite à ne pas dépasser. */
data class Deadline(val id: String, val name: String, val spoken: String, val dueDate: LocalDate? = null)

/**
 * Compteur kilométrique estimé : dernier relevé saisi par le conducteur plus la distance mesurée
 * par le GPS depuis. Les positions elles-mêmes ne sont jamais gardées.
 */
data class Odometer(val readingKm: Int? = null, val readingDate: LocalDate? = null, val gpsMeters: Double = 0.0) {
    val estimateKm: Int? get() = readingKm?.let { it + (gpsMeters / METERS_PER_KM).toInt() }

    val gpsKm: Int get() = (gpsMeters / METERS_PER_KM).toInt()

    /** Nouveau relevé : la distance GPS repart de zéro. */
    fun corrected(km: Int, date: LocalDate) = Odometer(km, date, 0.0)

    fun plus(meters: Double) = copy(gpsMeters = gpsMeters + meters)

    private companion object {
        const val METERS_PER_KM = 1_000.0
    }
}

/** Tout le suivi de la voiture à un instant donné : compteur, entretiens, échéances et pleins. */
data class FollowUp(
    val odometer: Odometer = Odometer(),
    val tasks: List<MaintenanceTask> = emptyList(),
    val deadlines: List<Deadline> = emptyList(),
    val fuel: List<FuelFill> = emptyList(),
) {
    /** Vrai tant que rien n'a été renseigné : ni kilométrage, ni entretien, ni échéance. */
    val isEmpty: Boolean
        get() = odometer.readingKm == null &&
            tasks.none { it.lastKm != null || it.lastDate != null } &&
            deadlines.none { it.dueDate != null }

    fun task(id: String): MaintenanceTask? = tasks.firstOrNull { it.id == id }
}
