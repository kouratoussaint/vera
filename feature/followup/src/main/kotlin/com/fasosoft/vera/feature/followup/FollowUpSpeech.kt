package com.fasosoft.vera.feature.followup

import java.time.LocalDate
import kotlin.math.absoluteValue
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Phrases du suivi, lues depuis `followup/phrases_fr.json`. */
@Serializable
data class FollowUpPhrases(
    val entretienDansKm: String,
    val entretienDansJours: String,
    val entretienMaintenant: String,
    val entretienRetardKm: String,
    val entretienRetardJours: String,
    val echeanceDans: String,
    val echeanceAujourdhui: String,
    val echeanceDemain: String,
    val echeanceExpiree: String,
    val jour: String,
    val jours: String,
    val rappel: String,
    val toutAJour: String,
    val prochainKm: String,
    val prochainJours: String,
    val suiviVide: String,
    val noteKm: String,
    val noteSansKm: String,
    val compteur: String,
    val compteurInconnu: String,
    val consommation: String,
    val consommationDernier: String,
    val consommationInconnue: String,
    val dernierPlein: String,
    val dernierPleinMontant: String,
    val aujourdhui: String,
    val hier: String,
    val ilYa: String,
    val aucunPlein: String,
    val depensesMois: String,
    val litresMois: String,
    val aucunPleinMois: String,
    val compteurNote: String,
    val compteurIncompris: String,
) {
    companion object {
        fun loadFrench(): FollowUpPhrases = Json.decodeFromString(serializer(), resource("/followup/phrases_fr.json"))
    }
}

/** Rappels à dire au démarrage, avec les identifiants à marquer comme rappelés aujourd'hui. */
data class Reminders(val text: String?, val ids: List<String>)

/** Ce que Vera dit du suivi : rappels au démarrage, réponses aux questions, confirmations. */
class FollowUpSpeech(internal val phrases: FollowUpPhrases) {
    /**
     * Rappels du démarrage : au plus [max] éléments bientôt dus ou en retard, chacun au plus une
     * fois par jour, les plus pressants d'abord.
     */
    fun reminders(followUp: FollowUp, today: LocalDate, remindedOn: Map<String, LocalDate>, max: Int = MAX_REMINDERS) =
        pressing(followUp, today)
            .filter { remindedOn[it.first] != today }
            .take(max)
            .let { picked ->
                val text = picked.takeIf { it.isNotEmpty() }
                    ?.let { list -> phrases.rappel.replace("{liste}", list.joinToString(" ") { it.second }) }
                Reminders(text, picked.map { it.first })
            }

    /** Réponse à « Vera, prochain entretien » : ce qui presse, sinon le prochain entretien. */
    fun summary(followUp: FollowUp, today: LocalDate): String {
        val urgent = pressing(followUp, today).take(MAX_SUMMARY)
        return when {
            followUp.isEmpty -> phrases.suiviVide
            urgent.isNotEmpty() -> urgent.joinToString(" ") { it.second }
            else -> listOfNotNull(phrases.toutAJour, next(followUp, today)).joinToString(" ")
        }
    }

    fun done(task: MaintenanceTask, km: Int?): String = when (km) {
        null -> phrases.noteSansKm.replace("{quoi}", task.spoken)
        else -> phrases.noteKm.replace("{quoi}", task.spoken).replace("{km}", km.toString())
    }

    fun odometer(odometer: Odometer): String =
        odometer.estimateKm?.let { phrases.compteur.replace("{km}", it.toString()) } ?: phrases.compteurInconnu

    fun task(status: TaskStatus): String? {
        val quoi = status.task.spoken
        val sentence = when {
            status.urgency != Urgency.SOON && status.urgency != Urgency.DUE -> return null
            status.drivenByKm -> kmSentence(checkNotNull(status.remainingKm))
            else -> daysSentence(checkNotNull(status.remainingDays))
        }
        return capitalized(sentence.replace("{quoi}", quoi))
    }

    fun deadline(status: DeadlineStatus): String? {
        val days = status.remainingDays
        if (days == null || status.urgency < Urgency.SOON) return null
        val sentence = when {
            days < 0 -> phrases.echeanceExpiree.replace("{jours}", phrases.dayCount(days))
            days == 0L -> phrases.echeanceAujourdhui
            days == 1L -> phrases.echeanceDemain
            else -> phrases.echeanceDans.replace("{jours}", phrases.dayCount(days))
        }
        return capitalized(sentence.replace("{quoi}", status.deadline.spoken))
    }

    private fun kmSentence(remaining: Int) = when {
        remaining < 0 -> phrases.entretienRetardKm.replace("{km}", remaining.absoluteValue.toString())
        remaining == 0 -> phrases.entretienMaintenant
        else -> phrases.entretienDansKm.replace("{km}", remaining.toString())
    }

    private fun daysSentence(remaining: Long) = when {
        remaining < 0 -> phrases.entretienRetardJours.replace("{jours}", phrases.dayCount(remaining))
        remaining == 0L -> phrases.entretienMaintenant
        else -> phrases.entretienDansJours.replace("{jours}", phrases.dayCount(remaining))
    }

    /** Éléments bientôt dus ou en retard : (identifiant, phrase), en retard d'abord, échéances avant entretiens. */
    private fun pressing(followUp: FollowUp, today: LocalDate): List<Pair<String, String>> {
        val deadlines = FollowUpPlanner.deadlines(followUp, today).mapNotNull { status ->
            deadline(status)?.let { Triple(status.urgency, status.deadline.id, it) }
        }
        val tasks = FollowUpPlanner.tasks(followUp, today).mapNotNull { status ->
            task(status)?.let { Triple(status.urgency, status.task.id, it) }
        }
        return (deadlines + tasks).sortedByDescending { it.first }.map { it.second to it.third }
    }

    private fun next(followUp: FollowUp, today: LocalDate): String? {
        val statuses = FollowUpPlanner.tasks(followUp, today).filter { it.urgency == Urgency.OK }
        statuses.filter { it.remainingKm != null }.minByOrNull { checkNotNull(it.remainingKm) }?.let {
            return phrases.prochainKm.replace("{quoi}", it.task.spoken).replace("{km}", it.remainingKm.toString())
        }
        return statuses.filter { it.remainingDays != null }.minByOrNull { checkNotNull(it.remainingDays) }?.let {
            val days = phrases.dayCount(checkNotNull(it.remainingDays))
            phrases.prochainJours.replace("{quoi}", it.task.spoken).replace("{jours}", days)
        }
    }

    companion object {
        const val MAX_REMINDERS = 2
        const val MAX_SUMMARY = 3

        fun french() = FollowUpSpeech(FollowUpPhrases.loadFrench())
    }
}

internal fun FollowUpPhrases.dayCount(days: Long): String {
    val n = days.absoluteValue
    return if (n == 1L) jour else jours.replace("{n}", n.toString())
}

private fun capitalized(text: String) = text.replaceFirstChar { it.uppercaseChar() }

/** Réponse à « le compteur affiche … » (F17) ; [km] `null` si le nombre n'a pas été compris. */
fun FollowUpSpeech.odometerSet(km: Int?): String =
    km?.let { phrases.compteurNote.replace("{km}", it.toString()) } ?: phrases.compteurIncompris
