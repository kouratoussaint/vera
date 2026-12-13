package com.fasosoft.vera.mobile.data

import com.fasosoft.vera.core.sync.PaperData
import com.fasosoft.vera.core.sync.TaskData
import java.time.LocalDate

/** Urgence calculée par Vera (mêmes noms que `Urgency` du carnet). */
internal enum class Urgency {
    DUE,
    SOON,
    OK,
    UNKNOWN,
    ;

    companion object {
        fun of(name: String): Urgency = entries.firstOrNull { it.name == name } ?: UNKNOWN
    }
}

/** Couleur d'une valeur ou d'une pastille : ambre bientôt, rouge dépassé, cyan sinon, vert « à jour ». */
internal enum class Tone { DANGER, WARNING, ACCENT, POSITIVE, NEUTRAL }

/** Une échéance de l'accueil (entretien ou papier). */
internal data class Due(val name: String, val text: String, val urgency: Urgency, val paper: Boolean, val rank: Long)

/** Pastille et détail d'un papier (onglet Papiers du suivi). */
internal data class PaperLine(val name: String, val detail: String, val badge: String, val tone: Tone)

/** Ligne d'un entretien : texte du reste, couleur, usure de 0 à 1 pour la jauge. */
internal data class TaskLine(val name: String, val text: String, val tone: Tone, val wear: Double)

/**
 * Le suivi copié de Vera, mis en mots pour les écrans (maquettes MobileAccueil, MobileSuivi,
 * MobileSuiviOnglets). Vera a déjà calculé les restes et l'urgence ; ici on choisit quoi dire.
 */
internal object FollowView {
    private const val SOON_KM = 500

    /** Usée aux trois quarts : en ambre, comme la vidange des maquettes (82 %). */
    private const val WORN = 0.75
    private const val SOON_DAYS = 15L
    private const val KM_PER_DAY = 40
    private const val YEAR_DAYS = 365L

    /** Un papier se signale en ambre dans le mois qui précède (maquette : assurance, 23 j). */
    private const val PAPER_SOON_DAYS = 30L
    private const val RANK_UNKNOWN = Long.MAX_VALUE / 2

    fun dues(tasks: List<TaskData>, papers: List<PaperData>, limit: Int): List<Due> {
        val fromTasks = tasks.map { Due(it.name, taskText(it), Urgency.of(it.urgency), paper = false, rank = rank(it)) }
        val fromPapers = papers.filter { it.dueDate != null }.map {
            Due(
                it.name,
                it.remainingDays?.let(Words::inDays) ?: "—",
                Urgency.of(it.urgency),
                true,
                it.remainingDays ?: 0,
            )
        }
        return (fromTasks + fromPapers).filter { it.urgency != Urgency.UNKNOWN }
            .sortedWith(compareBy<Due> { it.urgency.ordinal }.thenBy { it.rank }).take(limit)
    }

    fun task(task: TaskData): TaskLine {
        val urgency = Urgency.of(task.urgency)
        val wear = (task.wear ?: 0.0).coerceIn(0.0, 1.0)
        val tone = when {
            urgency == Urgency.DUE -> Tone.DANGER
            urgency == Urgency.SOON || wear >= WORN -> Tone.WARNING
            else -> Tone.ACCENT
        }
        return TaskLine(task.name, taskText(task), tone, wear)
    }

    /** Entretiens : les plus pressants d'abord. */
    val taskOrder: Comparator<TaskData> = compareBy<TaskData> { Urgency.of(it.urgency).ordinal }.thenBy { rank(it) }

    fun tasks(tasks: List<TaskData>): List<TaskLine> = tasks.sortedWith(taskOrder).map(::task)

    fun paper(paper: PaperData, today: LocalDate): PaperLine {
        val (badge, tone) = badge(paper)
        return PaperLine(paper.name, detail(paper, today), badge, tone)
    }

    private fun badge(paper: PaperData): Pair<String, Tone> {
        val left = paper.remainingDays
        val urgency = Urgency.of(paper.urgency)
        return when {
            paper.dueDate == null || left == null -> "à jour" to Tone.POSITIVE
            left < 0 -> "expiré" to Tone.DANGER
            urgency == Urgency.DUE -> "$left j" to Tone.DANGER
            urgency == Urgency.SOON || left <= PAPER_SOON_DAYS -> "$left j" to Tone.WARNING
            left <= YEAR_DAYS -> Words.span(left) to Tone.ACCENT
            else -> "à jour" to Tone.POSITIVE
        }
    }

    private fun detail(paper: PaperData, today: LocalDate): String {
        val due = Words.date(paper.dueDate) ?: return "sans échéance"
        val left = paper.remainingDays ?: java.time.temporal.ChronoUnit.DAYS.between(today, due)
        return when {
            left < 0 -> "expiré le ${Words.dayMonth(due)}"
            due.year == today.year || left <= YEAR_DAYS -> "expire le ${Words.dayMonth(due)}"
            else -> "valide jusqu’en ${due.year}"
        }
    }

    /** Ce qui reste avant un entretien : en km si c'est le kilométrage qui presse, sinon en temps. */
    fun taskText(task: TaskData): String {
        val km = task.remainingKm
        val days = task.remainingDays
        return when {
            km != null && (days == null || pressure(km) >= pressure(days)) -> Words.km(km)
            days != null -> Words.inDays(days)
            else -> "à renseigner"
        }
    }

    private fun pressure(km: Int) = when {
        km <= 0 -> 2
        km <= SOON_KM -> 1
        else -> 0
    }

    private fun pressure(days: Long) = when {
        days <= 0 -> 2
        days <= SOON_DAYS -> 1
        else -> 0
    }

    /** Pour trier : jours estimés avant l'échéance (≈ 40 km par jour pour les kilomètres). */
    private fun rank(task: TaskData): Long =
        listOfNotNull(task.remainingDays, task.remainingKm?.let { (it / KM_PER_DAY).toLong() }).minOrNull()
            ?: RANK_UNKNOWN
}
