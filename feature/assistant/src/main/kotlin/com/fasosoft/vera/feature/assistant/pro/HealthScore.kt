package com.fasosoft.vera.feature.assistant.pro

import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.followup.FollowUpPlanner
import com.fasosoft.vera.feature.followup.Urgency
import com.fasosoft.vera.feature.obd.ObdSnapshot
import java.time.LocalDate

/** Ce qui fait baisser le score de santé, avec ce que Vera en dit ([subject] : « la vidange »…). */
data class HealthIssue(val kind: Kind, val penalty: Int, val subject: String = "", val count: Int = 1) {
    enum class Kind { TASK_DUE, TASK_SOON, DEADLINE_DUE, DEADLINE_SOON, CODES, WARNING_LIGHT, BATTERY, HOT }
}

/** Score de santé sur 100 et ses raisons, de la plus lourde à la plus légère. */
data class HealthReport(val score: Int, val issues: List<HealthIssue>, val engineRead: Boolean)

/**
 * Score de santé du véhicule (F22) : part de 100 et retire des points pour chaque entretien ou
 * échéance en retard ou proche, chaque code défaut, le voyant moteur, une batterie faible ou un
 * moteur trop chaud. Sans boîtier OBD branché, seul le carnet compte.
 */
object HealthScore {
    const val MAX = 100
    const val TASK_DUE = 15
    const val TASK_SOON = 5
    const val DEADLINE_DUE = 20
    const val DEADLINE_SOON = 5
    const val PER_CODE = 10
    const val CODES_MAX = 30
    const val WARNING_LIGHT = 10
    const val BATTERY = 10
    const val HOT = 20
    const val HOT_C = 105
    const val BATTERY_OFF_V = 12.0
    const val BATTERY_RUNNING_V = 13.2

    fun compute(followUp: FollowUp, obd: ObdSnapshot, today: LocalDate): HealthReport {
        val issues = (carnet(followUp, today) + engine(obd)).sortedByDescending { it.penalty }
        return HealthReport((MAX - issues.sumOf { it.penalty }).coerceAtLeast(0), issues, obd.connected)
    }

    private fun carnet(followUp: FollowUp, today: LocalDate): List<HealthIssue> {
        val tasks = FollowUpPlanner.tasks(followUp, today).mapNotNull { status ->
            when (status.urgency) {
                Urgency.DUE -> HealthIssue(HealthIssue.Kind.TASK_DUE, TASK_DUE, status.task.spoken)
                Urgency.SOON -> HealthIssue(HealthIssue.Kind.TASK_SOON, TASK_SOON, status.task.spoken)
                else -> null
            }
        }
        val deadlines = FollowUpPlanner.deadlines(followUp, today).mapNotNull { status ->
            when (status.urgency) {
                Urgency.DUE -> HealthIssue(HealthIssue.Kind.DEADLINE_DUE, DEADLINE_DUE, status.deadline.spoken)
                Urgency.SOON -> HealthIssue(HealthIssue.Kind.DEADLINE_SOON, DEADLINE_SOON, status.deadline.spoken)
                else -> null
            }
        }
        return tasks + deadlines
    }

    private fun engine(obd: ObdSnapshot): List<HealthIssue> {
        if (!obd.connected) return emptyList()
        val codes = obd.codes.orEmpty().size
        val readings = obd.readings
        val running = (readings?.rpm ?: 0) > 0
        val volts = readings?.voltage
        val weak = volts != null && volts < if (running) BATTERY_RUNNING_V else BATTERY_OFF_V
        return listOfNotNull(
            HealthIssue(HealthIssue.Kind.CODES, (codes * PER_CODE).coerceAtMost(CODES_MAX), count = codes)
                .takeIf { codes > 0 },
            HealthIssue(HealthIssue.Kind.WARNING_LIGHT, WARNING_LIGHT).takeIf { obd.milOn },
            HealthIssue(HealthIssue.Kind.BATTERY, BATTERY).takeIf { weak },
            HealthIssue(HealthIssue.Kind.HOT, HOT).takeIf { (readings?.coolantC ?: 0) >= HOT_C },
        )
    }
}
