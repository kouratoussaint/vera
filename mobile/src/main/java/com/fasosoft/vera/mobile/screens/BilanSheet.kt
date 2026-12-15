package com.fasosoft.vera.mobile.screens

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.MonthReport
import com.fasosoft.vera.mobile.data.MonthReports
import com.fasosoft.vera.mobile.data.TripBook
import com.fasosoft.vera.mobile.data.Words
import com.fasosoft.vera.mobile.databinding.ItemStatBinding
import com.fasosoft.vera.mobile.databinding.ViewBilanBinding
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Icons
import com.fasosoft.vera.mobile.ui.Sheet
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Un chiffre du bilan : libellé, valeur, unité, écart au mois d'avant et sa couleur, phrase lue. */
internal class Stat(
    val label: String,
    val value: String,
    val unit: String,
    val delta: String? = null,
    @ColorRes val tone: Int = R.color.vm_text_secondary,
    val spoken: String = "$label : $value $unit",
)

/**
 * Dev Vera Mobile, Vera Mobile 0.18 (planche MobileBilanExport) : bilan d'un mois, comparé au mois
 * d'avant (vert : mieux, ambre : plus cher), entretiens faits, et « Exporter en CSV ». Les flèches
 * passent d'un mois à l'autre parmi ceux qui ont des trajets ou des pleins.
 */
internal class BilanSheet private constructor(private val context: Context, private val actions: ScreenActions) {
    private val copy = CopyStore.copy(context)
    private val trips = SyncRead.trips(copy)
    private val fills = SyncRead.fills(copy)
    private val tasks = SyncRead.tasks(copy)
    private val months = MonthReports.months(trips, fills)
    private val sheet = Sheet(context, context.getString(R.string.bilan_title))
    private val b = ViewBilanBinding.inflate(LayoutInflater.from(context), sheet.content, true)
    private var month = LocalDate.now().withDayOfMonth(1)

    private fun open(start: LocalDate) {
        actions.play(Sound.SHEET)
        month = start.withDayOfMonth(1)
        Icons.lead(b.bilanDrive, R.drawable.ic_vm_trips)
        Icons.lead(b.bilanFuel, R.drawable.ic_vm_fuel)
        Icons.lead(b.bilanTasks, R.drawable.ic_vm_maintenance)
        b.bilanFuel.setText(R.string.bilan_fuel)
        b.bilanTasks.setText(R.string.bilan_tasks)
        b.bilanPrev.setOnClickListener { step(-1) }
        b.bilanNext.setOnClickListener { step(1) }
        sheet.noSave()
        sheet.outline(context.getString(R.string.export_title), R.drawable.ic_vm_file_csv) {
            actions.play(Sound.TAP)
            sheet.dismiss()
            ExportSheet.show(context, actions, month)
        }
        fill()
        sheet.show()
    }

    private fun step(by: Long) {
        actions.play(Sound.TAP)
        month = month.plusMonths(by)
        fill()
    }

    private fun fill() {
        val report = MonthReports.of(month, trips, fills, tasks)
        b.bilanMonth.text = MONTH.format(month).replaceFirstChar { it.uppercase() }
        b.bilanPrev.isEnabled = months.any { it < month }
        b.bilanNext.isEnabled = months.any { it > month } && month < LocalDate.now().withDayOfMonth(1)
        b.bilanPrev.alpha = if (b.bilanPrev.isEnabled) 1f else DIM
        b.bilanNext.alpha = if (b.bilanNext.isEnabled) 1f else DIM
        b.bilanDrive.text = context.getString(R.string.bilan_drive, MONTH_ONLY.format(month.minusMonths(1)))
        BilanStats.drive(context, report).zip(listOf(b.statKm, b.statTrips, b.statTime, b.statScore), ::show)
        BilanStats.fuel(context, report).zip(listOf(b.statFills, b.statLiters, b.statAmount, b.statPer100), ::show)
        done(report)
    }

    private fun show(stat: Stat, view: ItemStatBinding) {
        view.statLabel.text = stat.label
        view.statValue.text = stat.value
        view.statUnit.text = stat.unit
        view.statDelta.text = stat.delta
        view.statDelta.visibility = if (stat.delta == null) View.GONE else View.VISIBLE
        view.statDelta.setTextColor(ContextCompat.getColor(context, stat.tone))
        view.root.contentDescription =
            listOfNotNull(stat.spoken, stat.delta?.let { context.getString(R.string.bilan_vs, it) })
                .joinToString(", ")
    }

    private fun done(report: MonthReport) {
        b.bilanDone.removeAllViews()
        val inflater = LayoutInflater.from(context)
        if (report.done.isEmpty()) {
            Rows.note(b.bilanDone, R.string.bilan_no_tasks)
            return
        }
        report.done.forEach { task ->
            val row = inflater.inflate(R.layout.item_bilan_task, b.bilanDone, false) as TextView
            row.text = context.getString(R.string.bilan_task_done, task.name, Words.dayMonth(task.date))
            Icons.lead(row, IconChoice.task(task.name), ICON_DP, R.color.vm_accent)
            b.bilanDone.addView(row)
        }
    }

    companion object {
        private val MONTH = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.FRENCH)
        private val MONTH_ONLY = DateTimeFormatter.ofPattern("LLLL", Locale.FRENCH)
        private const val DIM = 0.35f
        private const val ICON_DP = 18

        fun show(context: Context, actions: ScreenActions, month: LocalDate = LocalDate.now()) =
            BilanSheet(context, actions).open(month)
    }
}

/** Les huit chiffres du bilan, en mots (pur, sauf les textes de l'appli). */
internal object BilanStats {
    fun drive(context: Context, report: MonthReport): List<Stat> {
        val now = report.now
        val before = report.before
        val minutes = now.minutes - before.minutes
        val time = if (before.trips == 0) null else (if (minutes < 0) "−" else "+") + TripBook.duration(abs(minutes))
        return listOf(
            Stat(
                context.getString(R.string.stat_km),
                Words.thousands(now.km.roundToInt()),
                "km",
                MonthReports.percent(now.km, before.km),
                spoken = context.getString(R.string.stat_km_spoken, Words.thousands(now.km.roundToInt())),
            ),
            Stat(
                context.getString(R.string.stat_trips),
                now.trips.toString(),
                "",
                MonthReports.gap(now.trips.toDouble(), before.trips.toDouble().takeIf { before.trips > 0 }),
            ),
            Stat(context.getString(R.string.stat_time), TripBook.duration(now.minutes), "", time),
            Stat(
                context.getString(R.string.stat_score),
                now.score?.let { Words.decimal(it) } ?: "—",
                "/10",
                MonthReports.gap(now.score, before.score, 1),
                tone(now.score, before.score, higherIsBetter = true),
                context.getString(R.string.stat_score_spoken, now.score?.let { Words.decimal(it) } ?: "—"),
            ),
        )
    }

    fun fuel(context: Context, report: MonthReport): List<Stat> {
        val now = report.now
        val before = report.before
        val per100 = now.per100?.let { Words.decimal(it) } ?: "—"
        return listOf(
            Stat(context.getString(R.string.stat_fills), now.fills.toString(), ""),
            Stat(
                context.getString(R.string.stat_liters),
                Words.thousands(now.liters.roundToInt()),
                "L",
                spoken = context.getString(R.string.stat_liters_spoken, Words.thousands(now.liters.roundToInt())),
            ),
            Stat(
                context.getString(R.string.stat_amount),
                Words.thousands(now.amount),
                context.getString(R.string.fuel_unit_money),
                MonthReports.percent(now.amount.toDouble(), before.amount.toDouble()),
                tone(now.amount.toDouble(), before.amount.toDouble(), higherIsBetter = false),
                context.getString(R.string.stat_amount_spoken, Words.thousands(now.amount)),
            ),
            Stat(
                context.getString(R.string.stat_per100),
                per100,
                "L/100",
                MonthReports.gap(now.per100, before.per100, 1),
                tone(now.per100, before.per100, higherIsBetter = false),
                context.getString(R.string.stat_per100_spoken, per100),
            ),
        )
    }

    /** Vert si c'est mieux, ambre si c'est moins bien, sinon la couleur des textes secondaires. */
    @ColorRes
    fun tone(now: Double?, before: Double?, higherIsBetter: Boolean): Int = when {
        now == null || before == null || before <= 0.0 || now == before -> R.color.vm_text_secondary
        (now > before) == higherIsBetter -> R.color.vm_positive
        else -> R.color.vm_warning
    }
}
