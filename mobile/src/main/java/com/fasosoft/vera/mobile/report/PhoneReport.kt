package com.fasosoft.vera.mobile.report

import com.fasosoft.vera.core.sync.EngineData
import com.fasosoft.vera.core.sync.PhoneCopy
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.core.sync.TaskData
import com.fasosoft.vera.feature.obd.DtcCatalog
import com.fasosoft.vera.mobile.data.Ages
import com.fasosoft.vera.mobile.data.FollowView
import com.fasosoft.vera.mobile.data.FuelStats
import com.fasosoft.vera.mobile.data.Health
import com.fasosoft.vera.mobile.data.Words
import java.time.LocalDate

/** Une partie du rapport : titre et lignes. */
internal data class ReportSection(val title: String, val lines: List<String>)

/** Rapport prêt à mettre en page : titre, parties, pied de page (même forme que celui de Vera, F29). */
internal data class PhoneReport(val title: String, val footer: String, val sections: List<ReportSection>)

/**
 * Le rapport pour le garagiste (lot M3), fait sur le téléphone à partir de la copie de Vera : véhicule
 * et compteur, santé, codes défaut expliqués, entretiens (dernière fois, intervalle, reste), papiers,
 * derniers pleins et consommation.
 */
internal object PhoneReports {
    private const val FILLS = 10

    /** « Vidange : fait 10 sept., 144 560 km ; prochain dans 1 240 km ». */
    private fun taskLine(task: TaskData): String {
        val last = listOfNotNull(
            Words.date(task.lastDate)?.let(Words::dayMonth),
            task.lastKm?.let {
                "${Words.thousands(it)} km"
            },
        )
            .joinToString(", ").ifEmpty { "jamais noté" }
        return "${task.name} : fait $last ; prochain ${FollowView.taskText(task)}"
    }

    /** Consommation moyenne et derniers pleins. */
    private fun fuelLines(copy: PhoneCopy, today: LocalDate): List<String> {
        val fills = FuelStats.summary(SyncRead.fills(copy), today)
        return listOfNotNull(fills.average?.let { "Consommation moyenne : ${Words.decimal(it)} L/100 km" }) +
            fills.lines.take(FILLS).map { line ->
                val date = Words.date(line.fill.date)?.let(Words::dayMonth) ?: line.fill.date
                "$date : ${Words.decimal(line.fill.liters)} L à ${Words.thousands(line.fill.km)} km" +
                    (line.per100?.let { " (${Words.decimal(it)} L/100)" } ?: "")
            }
    }

    /** Codes défaut expliqués (catalogue de Vera), voyant moteur. */
    private fun engineLines(engine: EngineData?, codes: DtcCatalog): List<String> {
        val faults = engine?.codes.orEmpty().map { code ->
            codes.explain(code).let { "${it.code} : ${it.description}" }
        }
        val lines = when {
            engine == null || !engine.connected && engine.codes == null -> listOf("Boîtier OBD non lu.")
            faults.isEmpty() -> listOf("Aucun code défaut.")
            else -> faults
        }
        return lines + listOfNotNull("Voyant moteur allumé.".takeIf { engine?.milOn == true })
    }

    fun build(copy: PhoneCopy, codes: DtcCatalog, today: LocalDate): PhoneReport {
        val vehicle = SyncRead.vehicle(copy)
        val tasks = SyncRead.tasks(copy)
        val papers = SyncRead.papers(copy)
        val engine = SyncRead.engine(copy)
        val score = Health.score(tasks, papers, engine)
        val head = listOfNotNull(
            vehicle?.name?.let { "Véhicule : $it" },
            vehicle?.driver?.takeIf { it.isNotBlank() }?.let { "Conducteur : $it" },
            vehicle?.odometerKm?.let { "Kilométrage : ${Words.thousands(it)} km" },
            "Santé : $score sur 100 (${Health.label(score).lowercase()})",
        )
        val faults = engine?.codes.orEmpty().map { code ->
            codes.explain(code).let { "${it.code} : ${it.description}" }
        }
        val engineLines = when {
            engine == null || !engine.connected && engine.codes == null -> listOf("Boîtier OBD non lu.")
            faults.isEmpty() -> listOf("Aucun code défaut.")
            else -> faults
        } + listOfNotNull("Voyant moteur allumé.".takeIf { engine?.milOn == true })
        val taskLines = tasks.sortedWith(FollowView.taskOrder).map(::taskLine)
        val paperLines = papers.map { "${it.name} : ${FollowView.paper(it, today).detail}" }
        val fuelLines = fuelLines(copy, today)
        val sections = listOf(
            ReportSection("Véhicule", head),
            ReportSection("Moteur", engineLines(engine, codes)),
            ReportSection("Entretiens", taskLines.ifEmpty { listOf("Aucun entretien noté.") }),
            ReportSection("Papiers", paperLines.ifEmpty { listOf("Aucun papier noté.") }),
            ReportSection("Carburant", fuelLines.ifEmpty { listOf("Aucun plein noté.") }),
        )
        val readAt = copy.readAt?.let { "Données de Vera du ${Ages.moment(it)}. " }.orEmpty()
        return PhoneReport(
            "Rapport pour le garagiste — ${Words.dayMonth(today)} ${today.year}",
            readAt + "Établi par Vera Mobile, sans internet.",
            sections,
        )
    }
}
