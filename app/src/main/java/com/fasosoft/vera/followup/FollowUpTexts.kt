package com.fasosoft.vera.followup

import android.content.Context
import androidx.annotation.AttrRes
import com.fasosoft.vera.R
import com.fasosoft.vera.data.followup.LogEntry
import com.fasosoft.vera.feature.followup.DeadlineStatus
import com.fasosoft.vera.feature.followup.MaintenanceTask
import com.fasosoft.vera.feature.followup.Odometer
import com.fasosoft.vera.feature.followup.TaskStatus
import com.fasosoft.vera.feature.followup.Urgency
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Un texte d'état et sa couleur (cyan : à jour, ambre : bientôt, rouge : à faire). */
data class StatusText(val text: String, @AttrRes val color: Int)

/** Textes affichés sur l'écran Suivi. */
class FollowUpTexts(private val context: Context) {
    private val numbers = NumberFormat.getIntegerInstance(Locale.FRENCH)
    private val dates = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)

    fun km(value: Int): String = numbers.format(value)

    fun date(value: LocalDate): String = dates.format(value)

    fun odometer(odometer: Odometer): String = odometer.estimateKm
        ?.let { context.getString(R.string.follow_up_odometer_value, km(it)) }
        ?: context.getString(R.string.follow_up_odometer_unknown)

    fun odometerDetail(odometer: Odometer): String {
        val reading = odometer.readingKm ?: return context.getString(R.string.follow_up_odometer_hint)
        val day = odometer.readingDate?.let(::date).orEmpty()
        return context.getString(R.string.follow_up_odometer_detail, day, km(reading), km(odometer.gpsKm))
    }

    fun interval(task: MaintenanceTask): String {
        val everyKm = task.intervalKm?.let(::km)
        val everyMonths = task.intervalMonths?.let(::months)
        return when {
            everyKm != null && everyMonths != null ->
                context.getString(R.string.follow_up_every_km_months, everyKm, everyMonths)
            everyKm != null -> context.getString(R.string.follow_up_every_km, everyKm)
            everyMonths != null -> context.getString(R.string.follow_up_every_months, everyMonths)
            else -> context.getString(R.string.follow_up_every_none)
        }
    }

    fun task(status: TaskStatus): StatusText {
        val due = listOfNotNull(
            status.task.dueKm?.let { context.getString(R.string.follow_up_at_km, km(it)) },
            status.task.dueDate?.let { context.getString(R.string.follow_up_on_date, date(it)) },
        ).joinToString(" ${context.getString(R.string.follow_up_or)} ")
        return when {
            due.isEmpty() -> StatusText(context.getString(R.string.follow_up_task_unknown), R.attr.veraTextSecondary)
            status.urgency == Urgency.DUE -> StatusText(
                context.getString(R.string.follow_up_task_due, due),
                R.attr.veraDanger,
            )
            else -> StatusText(context.getString(R.string.follow_up_task_next, due), color(status.urgency))
        }
    }

    fun deadline(status: DeadlineStatus): StatusText {
        val dueDate = status.deadline.dueDate
        val days = status.remainingDays
        val text = when {
            dueDate == null || days == null -> context.getString(R.string.follow_up_deadline_unknown)
            days < 0 -> context.getString(R.string.follow_up_deadline_expired, date(dueDate))
            days == 0L -> context.getString(R.string.follow_up_deadline_today)
            status.urgency == Urgency.SOON ->
                context.getString(R.string.follow_up_deadline_soon, date(dueDate), this.days(days.toInt()))
            else -> context.getString(R.string.follow_up_deadline_ok, date(dueDate))
        }
        return StatusText(text, color(status.urgency))
    }

    fun log(entries: List<LogEntry>): String =
        entries.take(SHOWN_LOG).takeIf { it.isNotEmpty() }?.joinToString("\n") { entry ->
            val distance = entry.km?.let { context.getString(R.string.follow_up_odometer_value, km(it)) }
                ?: context.getString(R.string.follow_up_km_unknown)
            context.getString(R.string.follow_up_log_line, date(entry.date), entry.taskName, distance)
        } ?: context.getString(R.string.follow_up_log_empty)

    private fun days(count: Int) = context.resources.getQuantityString(R.plurals.follow_up_days, count, count)

    private fun months(count: Int) = context.resources.getQuantityString(R.plurals.follow_up_months, count, count)
}

@AttrRes
private fun color(urgency: Urgency): Int = when (urgency) {
    Urgency.UNKNOWN -> R.attr.veraTextSecondary
    Urgency.OK -> R.attr.veraPositive
    Urgency.SOON -> R.attr.veraWarning
    Urgency.DUE -> R.attr.veraDanger
}

/** Lignes du carnet affichées à l'écran Suivi ; le rapport garagiste les donne toutes. */
private const val SHOWN_LOG = 8
