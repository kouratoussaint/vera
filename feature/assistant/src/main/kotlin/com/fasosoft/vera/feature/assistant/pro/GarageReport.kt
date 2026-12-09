package com.fasosoft.vera.feature.assistant.pro

import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.followup.FollowUpPlanner
import com.fasosoft.vera.feature.followup.TaskStatus
import com.fasosoft.vera.feature.followup.Urgency
import com.fasosoft.vera.feature.obd.DtcCatalog
import com.fasosoft.vera.feature.obd.ObdSnapshot
import com.fasosoft.vera.feature.obd.VehicleSheet
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Une ligne du carnet d'entretien. */
data class ReportLog(val date: LocalDate, val task: String, val km: Int?)

/** Tout ce que le rapport rassemble sur le véhicule actif. */
data class ReportInput(
    val vehicleName: String,
    val sheet: VehicleSheet?,
    val followUp: FollowUp,
    val log: List<ReportLog>,
    val obd: ObdSnapshot,
    val pendingCodes: List<String>?,
    val today: LocalDate,
)

data class ReportSection(val title: String, val lines: List<String>)

/** Rapport prêt à mettre en page (PDF) ou à lire à l'écran. */
data class GarageReport(val title: String, val footer: String, val sections: List<ReportSection>) {
    fun toText(): String = (
        listOf(title) + sections.flatMap { section -> listOf("", section.title.uppercase()) + section.lines } +
            listOf("", footer)
        ).joinToString("\n")
}

/** Libellés du rapport, lus depuis `assistant/rapport_fr.json`. */
@Serializable
data class ReportPhrases(
    val titre: String,
    val etabli: String,
    val vehicule: String,
    val nom: String,
    val modele: String,
    val vin: String,
    val carburant: String,
    val kilometrage: String,
    val kmInconnu: String,
    val inconnu: String,
    val sante: String,
    val codes: String,
    val codesNonLus: String,
    val aucunCode: String,
    val voyant: String,
    val enAttente: String,
    val entretiens: String,
    val fait: String,
    val faitKm: String,
    val faitSansDate: String,
    val jamaisFait: String,
    val prochain: String,
    val prochainKm: String,
    val prochainDate: String,
    val ou: String,
    val enRetard: String,
    val bientot: String,
    val echeances: String,
    val echeance: String,
    val echeanceInconnue: String,
    val carnet: String,
    val carnetVide: String,
    val ligneCarnet: String,
) {
    companion object {
        private const val FRENCH_RESOURCE = "/assistant/rapport_fr.json"

        fun loadFrench(): ReportPhrases {
            val stream = checkNotNull(ReportPhrases::class.java.getResourceAsStream(FRENCH_RESOURCE)) {
                "Ressource introuvable : $FRENCH_RESOURCE"
            }
            return Json.decodeFromString(serializer(), stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
        }
    }
}

/**
 * Rapport pour le garagiste (F29) : véhicule, kilométrage, santé, codes défaut expliqués,
 * entretiens, échéances et carnet. Rien de personnel : ni prénom, ni position.
 */
class GarageReportBuilder(
    private val phrases: ReportPhrases,
    private val catalog: DtcCatalog,
    private val speech: ProSpeech,
) {
    fun build(input: ReportInput): GarageReport = GarageReport(
        title = "${phrases.titre} — ${input.vehicleName}",
        footer = phrases.etabli.replace("{date}", date(input.today)),
        sections = listOf(
            ReportSection(phrases.vehicule, vehicle(input)),
            ReportSection(
                phrases.sante,
                listOf(speech.health(HealthScore.compute(input.followUp, input.obd, input.today))),
            ),
            ReportSection(phrases.codes, codes(input)),
            ReportSection(phrases.entretiens, FollowUpPlanner.tasks(input.followUp, input.today).map(::task)),
            ReportSection(phrases.echeances, deadlines(input)),
            ReportSection(
                phrases.carnet,
                input.log.take(MAX_LOG).map { line ->
                    phrases.ligneCarnet.replace("{date}", date(line.date)).replace("{nom}", line.task)
                        .replace("{km}", line.km?.let { " · ${km(it)}" }.orEmpty())
                }.ifEmpty { listOf(phrases.carnetVide) },
            ),
        ),
    )

    /**
     * Version courte pour le QR code : le garagiste la lit avec son téléphone. Les sections
     * sont gardées dans l'ordre, coupées au-delà de [QR_MAX_CHARS] caractères.
     */
    fun qrText(report: GarageReport): String {
        val text = (listOf(report.title) + report.sections.flatMap { listOf("[${it.title}]") + it.lines })
            .joinToString("\n")
        return if (text.length <= QR_MAX_CHARS) text else text.take(QR_MAX_CHARS - 1).trimEnd() + "…"
    }

    private fun vehicle(input: ReportInput): List<String> {
        val sheet = input.sheet
        val model = listOfNotNull(sheet?.make, sheet?.modelYear?.toString()).joinToString(" ").ifEmpty {
            phrases.inconnu
        }
        val odometer = input.followUp.odometer.estimateKm?.let(::km) ?: phrases.kmInconnu
        return listOf(
            phrases.nom.replace("{valeur}", input.vehicleName),
            phrases.modele.replace("{valeur}", model),
            phrases.vin.replace("{valeur}", sheet?.vin ?: phrases.inconnu),
            phrases.carburant.replace("{valeur}", sheet?.fuel ?: phrases.inconnu),
            phrases.kilometrage.replace("{valeur}", odometer),
        )
    }

    private fun codes(input: ReportInput): List<String> {
        val obd = input.obd
        val stored = obd.codes
        if (!obd.connected || stored == null) return listOf(phrases.codesNonLus)
        val lines = stored.map { catalog.explain(it) }.map { "${it.code} — ${it.description}" } +
            input.pendingCodes.orEmpty().map { catalog.explain(it) }
                .map { phrases.enAttente.replace("{code}", it.code).replace("{texte}", it.description) }
        val light = if (obd.milOn) listOf(phrases.voyant) else emptyList()
        return light + lines.ifEmpty { listOf(phrases.aucunCode) }
    }

    private fun task(status: TaskStatus): String {
        val task = status.task
        val atKm = task.lastKm?.let { phrases.faitKm.replace("{km}", km(it)) }
        val lastDate = task.lastDate
        val done = when {
            lastDate != null ->
                phrases.fait.replace(
                    "{nom}",
                    task.name,
                ).replace("{date}", date(lastDate)).replace("{km}", atKm.orEmpty())
            atKm != null -> phrases.faitSansDate.replace("{nom}", task.name).replace("{km}", atKm)
            else -> phrases.jamaisFait.replace("{nom}", task.name)
        }
        val next = listOfNotNull(
            task.dueKm?.let { phrases.prochainKm.replace("{km}", km(it)) },
            task.dueDate?.let { phrases.prochainDate.replace("{date}", date(it)) },
        ).joinToString(" ${phrases.ou} ").takeIf { it.isNotEmpty() }?.let { phrases.prochain.replace("{quand}", it) }
        val urgency = when (status.urgency) {
            Urgency.DUE -> phrases.enRetard
            Urgency.SOON -> phrases.bientot
            else -> null
        }
        return listOfNotNull(done, next, urgency).joinToString(" ; ")
    }

    private fun deadlines(input: ReportInput): List<String> = input.followUp.deadlines.map { deadline ->
        deadline.dueDate?.let { phrases.echeance.replace("{nom}", deadline.name).replace("{date}", date(it)) }
            ?: phrases.echeanceInconnue.replace("{nom}", deadline.name)
    }

    companion object {
        const val MAX_LOG = 30
        const val QR_MAX_CHARS = 1_200
        private const val DIGIT_GROUP = 3
        private val DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy")

        fun french() = GarageReportBuilder(ReportPhrases.loadFrench(), DtcCatalog.loadFrench(), ProSpeech.french())

        fun date(value: LocalDate): String = value.format(DATE)

        /** « 148 320 km », avec des espaces simples : lisibles dans le PDF comme dans le QR code. */
        fun km(value: Int): String =
            value.toString().reversed().chunked(DIGIT_GROUP).joinToString(" ").reversed() + " km"
    }
}
