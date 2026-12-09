package com.fasosoft.vera.feature.followup

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Urgence d'un entretien ou d'une échéance, de la moins à la plus pressante. */
enum class Urgency {
    /** Pas assez d'informations pour le calculer (dernière fois ou date inconnue). */
    UNKNOWN,
    OK,

    /** Bientôt : dans moins de [FollowUpPlanner.SOON_KM] km ou de [FollowUpPlanner.SOON_DAYS] jours. */
    SOON,

    /** À faire maintenant ou déjà dépassé. */
    DUE,
}

/** Où en est un entretien : reste en kilomètres et en jours (négatif en cas de retard). */
data class TaskStatus(
    val task: MaintenanceTask,
    val remainingKm: Int?,
    val remainingDays: Long?,
    val urgency: Urgency,
) {
    /** Vrai quand c'est le kilométrage, plutôt que la date, qui rend l'entretien pressant. */
    val drivenByKm: Boolean
        get() = remainingKm != null &&
            (remainingDays == null || urgencyOfKm(remainingKm) >= urgencyOfDays(remainingDays))
}

/** Où en est une échéance : jours restants (négatif une fois dépassée). */
data class DeadlineStatus(val deadline: Deadline, val remainingDays: Long?, val urgency: Urgency)

/** Calcule l'urgence de chaque entretien et échéance. Sans Android, donc entièrement testable. */
object FollowUpPlanner {
    const val SOON_KM = 500
    const val SOON_DAYS = 15L

    fun status(task: MaintenanceTask, odometerKm: Int?, today: LocalDate): TaskStatus {
        val remainingKm = task.dueKm?.let { due -> odometerKm?.let { due - it } }
        val remainingDays = task.dueDate?.let { ChronoUnit.DAYS.between(today, it) }
        val urgency = listOfNotNull(remainingKm?.let(::urgencyOfKm), remainingDays?.let(::urgencyOfDays))
            .maxOrNull() ?: Urgency.UNKNOWN
        return TaskStatus(task, remainingKm, remainingDays, urgency)
    }

    fun status(deadline: Deadline, today: LocalDate): DeadlineStatus {
        val remainingDays = deadline.dueDate?.let { ChronoUnit.DAYS.between(today, it) }
        return DeadlineStatus(deadline, remainingDays, remainingDays?.let(::urgencyOfDays) ?: Urgency.UNKNOWN)
    }

    fun tasks(followUp: FollowUp, today: LocalDate): List<TaskStatus> =
        followUp.tasks.map { status(it, followUp.odometer.estimateKm, today) }

    fun deadlines(followUp: FollowUp, today: LocalDate): List<DeadlineStatus> =
        followUp.deadlines.map { status(it, today) }
}

internal fun urgencyOfKm(remainingKm: Int): Urgency = when {
    remainingKm <= 0 -> Urgency.DUE
    remainingKm <= FollowUpPlanner.SOON_KM -> Urgency.SOON
    else -> Urgency.OK
}

internal fun urgencyOfDays(remainingDays: Long): Urgency = when {
    remainingDays <= 0 -> Urgency.DUE
    remainingDays <= FollowUpPlanner.SOON_DAYS -> Urgency.SOON
    else -> Urgency.OK
}
