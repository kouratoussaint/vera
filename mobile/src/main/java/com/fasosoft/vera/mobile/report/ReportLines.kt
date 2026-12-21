package com.fasosoft.vera.mobile.report

import com.fasosoft.vera.core.sync.FillData
import com.fasosoft.vera.core.sync.PaperData
import com.fasosoft.vera.core.sync.TaskData
import com.fasosoft.vera.core.sync.TripData
import com.fasosoft.vera.mobile.data.FollowView
import com.fasosoft.vera.mobile.data.FuelStats
import com.fasosoft.vera.mobile.data.TaskHistory
import com.fasosoft.vera.mobile.data.Words
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Dev Vera Mobile, Vera Mobile 0.22.3 (« Rapport plus net ») : les lignes du rapport pour le garagiste
 * écrites pour être lues hors de l'appli : dates avec l'année, entretiens jamais notés regroupés sur
 * une ligne, fois d'avant tirées de l'historique (Vera 0.82), consommation mesurée sur les trajets.
 */
internal object ReportLines {
    /** Fois d'avant montrées sous un entretien. */
    private const val EARLIER = 3
    private const val FILLS = 10
    private const val PER_100 = 100.0
    private const val UNKNOWN = "à renseigner"

    /** « 24 juil. 2027 » : l'année toujours, car le rapport sort de l'appli. */
    fun fullDate(date: LocalDate): String = "${Words.dayMonth(date)} ${date.year}"

    /**
     * « Vidange : dernière fois le 10 sept. 2026, à 144 560 km ; à refaire dans 1 240 km », puis les fois
     * d'avant ; les entretiens jamais notés et sans échéance tiennent sur une ligne à la fin.
     */
    fun tasks(tasks: List<TaskData>): List<String> {
        val sorted = tasks.sortedWith(FollowView.taskOrder)
        val (noted, unnoted) = sorted.partition { TaskHistory.lines(it).isNotEmpty() || next(it) != null }
        val missing = unnoted.joinToString(", ") { it.name.replaceFirstChar { c -> c.lowercase(Locale.FRENCH) } }
        return noted.flatMap(::taskLines) + listOfNotNull(missing.ifEmpty { null }?.let { "Pas encore notés : $it." })
    }

    private fun taskLines(task: TaskData): List<String> {
        val done = TaskHistory.lines(task)
        val last = done.firstOrNull()?.let { done(it.date, it.km) } ?: "dernière fois non notée"
        val head = listOfNotNull(last, next(task)).joinToString(" ; ")
        val earlier = done.drop(1).take(EARLIER).map { done(it.date, it.km).removePrefix("dernière fois ") }
        return listOf("${task.name} : $head") +
            listOfNotNull(earlier.ifEmpty { null }?.let { "Fois d'avant : ${it.joinToString(" · ")}" })
    }

    /** « dernière fois le 10 sept. 2026, à 144 560 km ». */
    private fun done(date: LocalDate?, km: Int?): String = listOfNotNull(
        date?.let { "le ${fullDate(it)}" },
        km?.let { "à ${Words.thousands(it)} km" },
    ).joinToString(", ", prefix = "dernière fois ")

    /** « à refaire dans 1 240 km », « à refaire, déjà dépassé de 300 km » ; null si Vera ne le sait pas. */
    private fun next(task: TaskData): String? {
        val text = FollowView.taskText(task)
        return when {
            text == UNKNOWN -> null
            text.startsWith("dépassé") -> "à refaire, déjà $text"
            text.startsWith("en retard") -> "à refaire, $text"
            else -> "à refaire $text"
        }
    }

    /** « Assurance : expire le 24 juil. 2027, dans 7 mois », « expiré depuis le 3 mars 2026 ». */
    fun papers(papers: List<PaperData>, today: LocalDate): List<String> = papers.map { paper ->
        val due = Words.date(paper.dueDate)
        val left = due?.let { paper.remainingDays ?: ChronoUnit.DAYS.between(today, it) }
        val detail = when {
            due == null || left == null -> "sans échéance notée"
            left < 0 -> "expiré depuis le ${fullDate(due)}"
            else -> "expire le ${fullDate(due)}, ${Words.inDays(left)}"
        }
        "${paper.name} : $detail"
    }

    /** Consommation des pleins, consommation mesurée sur les trajets, derniers pleins. */
    fun fuel(fills: List<FillData>, trips: List<TripData>, today: LocalDate): List<String> {
        val summary = FuelStats.summary(fills, today)
        val average = summary.average?.let { "Consommation entre les pleins : ${Words.decimal(it)} L/100 km" }
        return listOfNotNull(average, measured(trips)) + summary.lines.take(FILLS).map { line ->
            val date = Words.date(line.fill.date)?.let(::fullDate) ?: line.fill.date
            "Plein du $date : ${Words.decimal(line.fill.liters)} L à ${Words.thousands(line.fill.km)} km" +
                (line.per100?.let { " (${Words.decimal(it)} L/100)" } ?: "")
        }
    }

    /** « Consommation mesurée sur les trajets : 6,9 L/100 km (12 trajets, 84 km) ». */
    private fun measured(trips: List<TripData>): String? {
        val counted = trips.filter { it.liters != null && it.km > 0 }
        val km = counted.sumOf { it.km }
        if (km <= 0.0) return null
        val per100 = counted.sumOf { it.liters ?: 0.0 } / km * PER_100
        val count = if (counted.size == 1) "1 trajet" else "${counted.size} trajets"
        return "Consommation mesurée sur les trajets : ${Words.decimal(per100)} L/100 km " +
            "($count, ${Words.thousands(Math.round(km))} km)"
    }
}
