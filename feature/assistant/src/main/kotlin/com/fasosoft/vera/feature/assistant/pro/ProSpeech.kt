package com.fasosoft.vera.feature.assistant.pro

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Phrases de la v1.2 « Pro », lues depuis `assistant/pro_fr.json`. */
@Serializable
data class ProPhrases(
    /** v0.56 : rappel des contrôles avant départ, une fois par semaine. */
    val controles: String,
    val santeParfaite: String,
    val sante: String,
    val et: String,
    val problemes: Map<String, String>,
    val ecoSouple: String,
    val ecoAcceleration: String,
    val ecoAccelerations: String,
    val ecoFreinage: String,
    val ecoFreinages: String,
    val ecoRegime: String,
    val ecoRegimes: String,
    val ecoEnCours: String,
    val ecoPasDeTrajet: String,
    val conducteur: String,
    val conducteurSansNom: String,
    val conducteurSuivant: String,
    val conducteurSuivantSansNom: String,
    val unSeulConducteur: String,
    val vehicule: String,
    val vehiculeSuivant: String,
    val unSeulVehicule: String,
) {
    companion object {
        private const val FRENCH_RESOURCE = "/assistant/pro_fr.json"

        fun loadFrench(): ProPhrases {
            val stream = checkNotNull(ProPhrases::class.java.getResourceAsStream(FRENCH_RESOURCE)) {
                "Ressource introuvable : $FRENCH_RESOURCE"
            }
            return Json.decodeFromString(serializer(), stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
        }
    }
}

/** Ce que Vera dit du score de santé (F22), de l'éco-conduite (F23) et du garage (F19). */
class ProSpeech(private val phrases: ProPhrases) {
    /** v0.56 : « C'est le jour des contrôles avant départ : pneus, niveaux et feux… » */
    fun checksDue(): String = phrases.controles

    /** « Santé de la voiture : 70 sur 100. À voir : la vidange à faire et un code défaut. » */
    fun health(report: HealthReport): String {
        if (report.issues.isEmpty()) return phrases.santeParfaite
        val items = report.issues.take(MAX_ISSUES).map(::issue)
        return phrases.sante.replace("{score}", report.score.toString()).replace("{liste}", list(items))
    }

    /** Conseil de fin de trajet : le défaut le plus fréquent, ou des félicitations. */
    fun ecoTip(summary: EcoSummary): String {
        val worst = listOf(
            Triple(summary.hardBrakings, phrases.ecoFreinage, phrases.ecoFreinages),
            Triple(summary.hardAccelerations, phrases.ecoAcceleration, phrases.ecoAccelerations),
            Triple(summary.highRevs, phrases.ecoRegime, phrases.ecoRegimes),
        ).maxBy { it.first }
        return when (worst.first) {
            0 -> phrases.ecoSouple
            1 -> worst.second
            else -> worst.third.replace("{n}", worst.first.toString())
        }
    }

    /** Réponse à « comment je conduis » ; [summary] `null` hors trajet. */
    fun ecoNow(summary: EcoSummary?): String =
        summary?.let { phrases.ecoEnCours.replace("{bilan}", ecoTip(it).replaceFirstChar(Char::lowercaseChar)) }
            ?: phrases.ecoPasDeTrajet

    fun driver(firstName: String): String =
        if (firstName.isBlank()) phrases.conducteurSansNom else phrases.conducteur.replace("{nom}", firstName)

    fun nextDriver(firstName: String?): String = when {
        firstName == null -> phrases.unSeulConducteur
        firstName.isBlank() -> phrases.conducteurSuivantSansNom
        else -> phrases.conducteurSuivant.replace("{nom}", firstName)
    }

    fun vehicle(name: String): String = phrases.vehicule.replace("{nom}", name)

    fun nextVehicle(name: String?): String =
        name?.let { phrases.vehiculeSuivant.replace("{nom}", it) } ?: phrases.unSeulVehicule

    private fun issue(issue: HealthIssue): String {
        val key = if (issue.kind == HealthIssue.Kind.CODES && issue.count == 1) "CODE" else issue.kind.name
        return phrases.problemes[key].orEmpty()
            .replace("{sujet}", issue.subject)
            .replace("{n}", issue.count.toString())
    }

    private fun list(items: List<String>): String =
        if (items.size == 1) items.first() else "${items.dropLast(1).joinToString(", ")} ${phrases.et} ${items.last()}"

    companion object {
        const val MAX_ISSUES = 3

        fun french() = ProSpeech(ProPhrases.loadFrench())
    }
}
