package com.fasosoft.vera.mobile.reminders

import com.fasosoft.vera.core.sync.ChecksData
import com.fasosoft.vera.core.sync.PaperData
import com.fasosoft.vera.core.sync.TaskData
import com.fasosoft.vera.mobile.data.FollowView
import com.fasosoft.vera.mobile.data.FuelAlert
import com.fasosoft.vera.mobile.data.FuelAlerts
import com.fasosoft.vera.mobile.data.Urgency
import com.fasosoft.vera.mobile.data.WeekChecks
import com.fasosoft.vera.mobile.data.Words
import com.fasosoft.vera.mobile.ui.Tab
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Un rappel à montrer ; [key] le rend unique (jamais montré deux fois). */
internal data class Reminder(val key: String, val title: String, val text: String, val tab: Tab = Tab.FOLLOWUP)

/**
 * Rappels sur le téléphone (lot M3), à partir de la copie de Vera :
 * - papiers : 30 jours, 7 jours, la veille et le jour même de l'échéance, puis une fois expiré ;
 *   le nom du papier en titre et sa date dans le texte, toujours (demande du porteur, 0.15) ;
 * - entretiens : quand Vera les dit proches, puis à faire (une fois chacun, jusqu'au prochain fait) ;
 * - contrôles de la semaine : samedi ou dimanche s'ils ne sont pas faits.
 * Une échéance manquée (téléphone éteint) n'envoie que le rappel le plus pressant.
 */
internal object ReminderRules {
    private val MONTH = java.time.format.DateTimeFormatter.ofPattern("LLLL", java.util.Locale.FRENCH)
    private const val MONTH_BEFORE = 30L
    private const val WEEK_BEFORE = 7L
    private val PAPER_DAYS = listOf(MONTH_BEFORE, WEEK_BEFORE, 1L, 0L)

    fun due(tasks: List<TaskData>, papers: List<PaperData>, checks: ChecksData?, today: LocalDate): List<Reminder> =
        papers.mapNotNull { paper(it, today) } + tasks.mapNotNull(::task) + listOfNotNull(checks(checks, today))

    /** Les rappels pas encore envoyés. */
    /** Alerte de consommation (0.19) : « 8,6 L/100 en décembre contre 7,1 d’habitude (+21 %). », vers Carburant. */
    fun fuel(alert: FuelAlert): Reminder = Reminder(
        FuelAlerts.key(alert),
        "Consommation plus forte",
        "${Words.decimal(alert.now)} L/100 en ${MONTH.format(alert.month)} contre ${Words.decimal(alert.usual)} " +
            "d’habitude (+${alert.percent} %). Touche pour voir.",
        Tab.FUEL,
    )

    fun fresh(all: List<Reminder>, sent: Set<String>): List<Reminder> = all.filter { it.key !in sent }

    private fun paper(paper: PaperData, today: LocalDate): Reminder? {
        val due = Words.date(paper.dueDate) ?: return null
        val left = ChronoUnit.DAYS.between(today, due)
        val step = if (left < 0) "expire" else PAPER_DAYS.lastOrNull { left <= it }?.toString()
        return step?.let {
            val text = when {
                left < 0 -> sentence("Expiré depuis le ${Words.dayMonth(due)}")
                left == 0L -> sentence("Expire aujourd’hui, le ${Words.dayMonth(due)}")
                left == 1L -> sentence("Expire demain, le ${Words.dayMonth(due)}")
                else -> sentence("Expire dans ${Words.days(left)}, le ${Words.dayMonth(due)}")
            }
            Reminder("papier:${paper.id}:${paper.dueDate}:$it", paper.name, text)
        }
    }

    private fun task(task: TaskData): Reminder? {
        val urgency = Urgency.of(task.urgency)
        if (urgency != Urgency.SOON && urgency != Urgency.DUE) return null
        val title = if (urgency == Urgency.DUE) "${task.name} à faire" else "${task.name} bientôt"
        val text = sentence(FollowView.taskText(task).replaceFirstChar { it.uppercase() })
        return Reminder("entretien:${task.id}:${task.lastDate}:${task.lastKm}:$urgency", title, text)
    }

    /** Un point final, sauf après une abréviation qui en a déjà un (« déc. »). */
    private fun sentence(text: String) = if (text.endsWith(".")) text else "$text."

    private fun checks(checks: ChecksData?, today: LocalDate): Reminder? {
        val weekend = today.dayOfWeek == DayOfWeek.SATURDAY || today.dayOfWeek == DayOfWeek.SUNDAY
        return if (checks != null && checks.due && weekend) {
            Reminder(
                "controles:${WeekChecks.week(today)}",
                "Contrôles de la semaine",
                "Pneus, huile, refroidissement, lave-glace, feux : à faire avant lundi.",
            )
        } else {
            null
        }
    }
}
