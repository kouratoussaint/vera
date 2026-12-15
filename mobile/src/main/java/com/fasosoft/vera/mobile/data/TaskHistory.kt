package com.fasosoft.vera.mobile.data

import com.fasosoft.vera.core.sync.DoneData
import com.fasosoft.vera.core.sync.TaskData
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Une fois où l'entretien a été fait, et l'écart avec la fois d'avant (km, mois) quand on le connaît. */
internal data class DoneLine(val date: LocalDate?, val km: Int?, val gapKm: Int?, val gapMonths: Long?)

/**
 * Dev Vera Mobile, Vera Mobile 0.22 (planche MobileRechercheHistorique) : l'historique d'un entretien
 * envoyé par Vera 0.82 (`TaskData.history`, du plus récent au plus ancien, 20 au plus). Avec une Vera
 * plus ancienne, seulement la dernière fois (`lastDate`, `lastKm`).
 */
internal object TaskHistory {
    fun lines(task: TaskData): List<DoneLine> {
        val done = task.history.ifEmpty {
            listOfNotNull(task.lastDate?.let { DoneData(it, task.lastKm) } ?: task.lastKm?.let { DoneData("", it) })
        }
        return done.mapIndexed { i, line ->
            val older = done.getOrNull(i + 1)
            val date = Words.date(line.date)
            val before = older?.let { Words.date(it.date) }
            DoneLine(
                date,
                line.km,
                line.km?.let { km -> older?.km?.let { km - it } },
                date?.let { now -> before?.let { ChronoUnit.MONTHS.between(it, now) } },
            )
        }
    }

    /** Écart moyen entre deux fois : km et mois ; null s'il n'y a pas deux fois connues. */
    fun average(lines: List<DoneLine>): Pair<Int?, Long?> = Pair(
        lines.mapNotNull { it.gapKm }.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
        lines.mapNotNull { it.gapMonths }.takeIf { it.isNotEmpty() }?.average()?.roundToLong(),
    )

    /** « 3 déc. · 148 012 km », avec l'année si ce n'est pas celle de [today]. */
    fun title(line: DoneLine, today: LocalDate): String = listOfNotNull(
        line.date?.let { if (it.year == today.year) Words.dayMonth(it) else "${Words.dayMonth(it)} ${it.year}" },
        line.km?.let { "${Words.thousands(it)} km" },
    ).joinToString(" · ").ifEmpty { "—" }

    /** « 9 612 km et 6 mois après la précédente » ; vide pour la plus ancienne. */
    fun gap(line: DoneLine): String = listOfNotNull(
        line.gapKm?.let { "${Words.thousands(it)} km" },
        line.gapMonths?.let { "$it mois" },
    ).joinToString(" et ").let { if (it.isEmpty()) "" else "$it après la précédente" }

    /** Les jours où [task] a été fait : l'historique, sinon la dernière fois. */
    fun dates(task: TaskData): List<LocalDate> = lines(task).mapNotNull { it.date }
}
