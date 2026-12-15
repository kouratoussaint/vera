package com.fasosoft.vera.core.sync

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Changements venus du téléphone (protocole 4, ADR 0044), un type de contenu par `kind`. Dates ISO.
 * Vera fait foi : elle les vérifie, les garde, et ne les applique qu'à l'arrêt, une seule fois.
 */
object ChangeKinds {
    const val FUEL_ENTRY = "FUEL_ENTRY"
    const val MAINTENANCE_DONE = "MAINTENANCE_DONE"
    const val SCHEDULE = "SCHEDULE"
    const val CHECK_DONE = "CHECK_DONE"
    const val PAPER = "PAPER"
    const val SETTING = "SETTING"

    val ALL = listOf(FUEL_ENTRY, MAINTENANCE_DONE, SCHEDULE, CHECK_DONE, PAPER, SETTING)
}

/** États d'un changement dans `ack`, et motifs de refus. */
object ChangeStates {
    const val QUEUED = "QUEUED"
    const val APPLIED = "APPLIED"
    const val REJECTED = "REJECTED"

    /** Ce que le téléphone a vu ([SyncMessage.Change.basis]) a changé sur Vera entre-temps, ou doublon. */
    const val CONFLICT = "conflict"

    /** Valeurs impossibles ou illisibles. */
    const val INVALID = "invalide"

    /** Type, entretien ou papier inconnu de Vera. */
    const val UNKNOWN = "inconnu"

    /** Réglage hors de la liste blanche. */
    const val FORBIDDEN = "interdit"

    /** v0.80 : le téléphone a été retiré de Vera avant que le changement ne s'applique. */
    const val FORGOTTEN = "oublie"
}

/** Un plein ([ChangeKinds.FUEL_ENTRY]). */
@Serializable
data class FuelEntryChange(
    val date: String,
    val km: Int,
    val liters: Double,
    val amount: Int? = null,
    val full: Boolean = true,
)

/** Un entretien fait ([ChangeKinds.MAINTENANCE_DONE]) ; [taskId] : identifiant de `TaskData`. */
@Serializable
data class MaintenanceDoneChange(val taskId: String, val date: String, val km: Int? = null)

/** Intervalle d'un entretien ([ChangeKinds.SCHEDULE]). */
@Serializable
data class ScheduleChange(val taskId: String, val intervalKm: Int? = null, val intervalMonths: Int? = null)

/** Contrôles de la semaine faits ([ChangeKinds.CHECK_DONE]), avec les points à régler. */
@Serializable
data class CheckDoneChange(val date: String, val problems: List<String> = emptyList())

/** Échéance d'un papier ([ChangeKinds.PAPER]) ; sans date, l'échéance est effacée. */
@Serializable
data class PaperChange(val paperId: String, val dueDate: String? = null)

/** Un réglage de la liste blanche ([ChangeKinds.SETTING], voir [SettingKeys]). */
@Serializable
data class SettingChange(val key: String, val value: JsonElement)
