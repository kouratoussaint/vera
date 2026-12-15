package com.fasosoft.vera.mobile.data

import com.fasosoft.vera.core.sync.FillData
import com.fasosoft.vera.core.sync.TaskData
import com.fasosoft.vera.core.sync.TripData
import java.time.LocalDate
import kotlin.math.roundToInt

/** Les chiffres d'un mois : conduite (trajets) et carburant (pleins). */
internal data class MonthFigures(
    val km: Double = 0.0,
    val trips: Int = 0,
    val minutes: Int = 0,
    val score: Double? = null,
    val fills: Int = 0,
    val liters: Double = 0.0,
    val amount: Int = 0,
    val per100: Double? = null,
)

/** Un entretien fait dans le mois : son nom et sa date. */
internal data class DoneTask(val name: String, val date: LocalDate)

/** Bilan de [month] (premier jour), comparé au mois d'avant. */
internal data class MonthReport(
    val month: LocalDate,
    val now: MonthFigures,
    val before: MonthFigures,
    val done: List<DoneTask>,
)

/**
 * Dev Vera Mobile, Vera Mobile 0.18 (planche MobileBilanExport) : bilan d'un mois calculé sur le
 * téléphone à partir de la copie des données de Vera, sans rien demander à Vera.
 */
internal object MonthReports {
    private const val PERCENT = 100

    fun of(month: LocalDate, trips: List<TripData>, fills: List<FillData>, tasks: List<TaskData>): MonthReport {
        val first = month.withDayOfMonth(1)
        val lines = FuelStats.lines(fills)
        // 0.22 : toutes les fois du mois, d'après l'historique de Vera 0.82 (sinon la dernière fois)
        val done = tasks.flatMap { task -> TaskHistory.dates(task).map { DoneTask(task.name, it) } }
            .filter { it.date.withDayOfMonth(1) == first }
            .sortedBy { it.date }
        return MonthReport(first, figures(first, trips, lines), figures(first.minusMonths(1), trips, lines), done)
    }

    /** Les mois qui ont des trajets ou des pleins, du plus ancien au plus récent (pour les flèches). */
    fun months(trips: List<TripData>, fills: List<FillData>): List<LocalDate> =
        (trips.map { it.date } + fills.map { it.date })
            .mapNotNull { Words.date(it)?.withDayOfMonth(1) }
            .distinct()
            .sorted()

    /** « +8 % » de [before] à [now] ; rien si l'un des deux manque. */
    fun percent(now: Double, before: Double): String? {
        if (before <= 0.0 || now <= 0.0) return null
        val change = ((now - before) / before * PERCENT).roundToInt()
        return "${sign(change.toDouble())}${kotlin.math.abs(change)} %"
    }

    /** « +0,3 », « −3 » : écart avec un signe ; [digits] chiffres après la virgule. */
    fun gap(now: Double?, before: Double?, digits: Int = 0): String? {
        if (now == null || before == null) return null
        val change = now - before
        val shown = if (digits == 0) {
            Words.thousands(kotlin.math.abs(change).roundToInt())
        } else {
            Words.decimal(kotlin.math.abs(change), digits)
        }
        return "${sign(change)}$shown"
    }

    private fun sign(value: Double) = if (value < 0) "−" else "+"

    private fun figures(first: LocalDate, trips: List<TripData>, lines: List<FillLine>): MonthFigures {
        val month = trips.filter { Words.date(it.date)?.withDayOfMonth(1) == first }
        val fuel = lines.filter { Words.date(it.fill.date)?.withDayOfMonth(1) == first }
        return MonthFigures(
            km = month.sumOf { it.km },
            trips = month.size,
            minutes = month.sumOf { it.minutes },
            score = month.mapNotNull { it.score }.takeIf { it.isNotEmpty() }?.average(),
            fills = fuel.size,
            liters = fuel.sumOf { it.fill.liters },
            amount = fuel.sumOf { it.fill.amount ?: 0 },
            per100 = fuel.mapNotNull { it.per100 }.takeIf { it.isNotEmpty() }?.average(),
        )
    }
}
