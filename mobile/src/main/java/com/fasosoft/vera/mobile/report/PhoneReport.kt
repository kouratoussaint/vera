package com.fasosoft.vera.mobile.report

import com.fasosoft.vera.core.sync.EngineData
import com.fasosoft.vera.core.sync.PhoneCopy
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.feature.obd.DtcCatalog
import com.fasosoft.vera.mobile.data.Ages
import com.fasosoft.vera.mobile.data.Health
import com.fasosoft.vera.mobile.data.Words
import java.time.LocalDate

/** Une partie du rapport : titre et lignes. */
internal data class ReportSection(val title: String, val lines: List<String>)

/** Rapport prêt à mettre en page : titre, parties, pied de page (même forme que celui de Vera, F29). */
internal data class PhoneReport(val title: String, val footer: String, val sections: List<ReportSection>)

/**
 * Le rapport pour le garagiste (lot M3), fait sur le téléphone à partir de la copie de Vera : véhicule
 * et compteur, santé, codes défaut expliqués, entretiens (dernière fois, fois d'avant, reste), papiers,
 * consommation et derniers pleins. Dev Vera Mobile, 0.22.3 : les lignes viennent de [ReportLines].
 */
internal object PhoneReports {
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
        val fuel = ReportLines.fuel(SyncRead.fills(copy), SyncRead.trips(copy), today)
        val sections = listOf(
            ReportSection("Véhicule", head),
            ReportSection("Moteur", engineLines(engine, codes)),
            ReportSection("Entretiens", ReportLines.tasks(tasks).ifEmpty { listOf("Aucun entretien noté.") }),
            ReportSection("Papiers", ReportLines.papers(papers, today).ifEmpty { listOf("Aucun papier noté.") }),
            ReportSection("Carburant", fuel.ifEmpty { listOf("Aucun plein noté.") }),
        )
        val readAt = copy.readAt?.let { "Données de Vera du ${Ages.moment(it)}. " }.orEmpty()
        return PhoneReport(
            "Rapport pour le garagiste — ${ReportLines.fullDate(today)}",
            readAt + "Établi par Vera Mobile, sans internet.",
            sections,
        )
    }
}
