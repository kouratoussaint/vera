package com.fasosoft.vera.feature.followup

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Entretiens et échéances proposés par défaut, lus depuis `followup/catalogue_fr.json`. */
@Serializable
data class FollowUpCatalog(val entretiens: List<TaskDefinition>, val echeances: List<DeadlineDefinition>) {
    @Serializable
    data class TaskDefinition(
        val id: String,
        val nom: String,
        val dit: String,
        val intervalleKm: Int? = null,
        val intervalleMois: Int? = null,
    )

    @Serializable
    data class DeadlineDefinition(val id: String, val nom: String, val dit: String)

    /** Entretiens avec les intervalles par défaut, encore jamais faits. */
    fun defaultTasks(): List<MaintenanceTask> =
        entretiens.map { MaintenanceTask(it.id, it.nom, it.dit, it.intervalleKm, it.intervalleMois) }

    fun defaultDeadlines(): List<Deadline> = echeances.map { Deadline(it.id, it.nom, it.dit) }

    companion object {
        fun loadFrench(): FollowUpCatalog = Json.decodeFromString(serializer(), resource("/followup/catalogue_fr.json"))
    }
}

internal fun resource(path: String): String {
    val stream = checkNotNull(FollowUpCatalog::class.java.getResourceAsStream(path)) { "Ressource introuvable : $path" }
    return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
}
