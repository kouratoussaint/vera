package com.fasosoft.vera.mobile.screens

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import com.fasosoft.vera.core.sync.ChangeKinds
import com.fasosoft.vera.core.sync.FillData
import com.fasosoft.vera.core.sync.FuelEntryChange
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.AppPrefs
import com.fasosoft.vera.mobile.FoldPrefs
import com.fasosoft.vera.mobile.FuelEntryActivity
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.changes.ChangeQueue
import com.fasosoft.vera.mobile.changes.Pending
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.FillLine
import com.fasosoft.vera.mobile.data.FuelAlerts
import com.fasosoft.vera.mobile.data.FuelMonths
import com.fasosoft.vera.mobile.data.FuelStats
import com.fasosoft.vera.mobile.data.Tone
import com.fasosoft.vera.mobile.data.Words
import com.fasosoft.vera.mobile.databinding.ItemFillBinding
import com.fasosoft.vera.mobile.databinding.ScreenFuelBinding
import com.fasosoft.vera.mobile.databinding.ViewStatBinding
import com.fasosoft.vera.mobile.motion.rise
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Fold
import com.fasosoft.vera.mobile.ui.FoldRow
import com.fasosoft.vera.mobile.ui.Icons
import com.fasosoft.vera.mobile.ui.Tab
import com.fasosoft.vera.mobile.ui.Tones
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Carburant (maquette MobileCarburant) : consommation moyenne, dépense du mois, prix moyen du
 * litre, courbe des 12 derniers pleins mesurés, puis la liste des pleins (ceux saisis ici « en
 * attente » en tête). « Ajouter un plein » ouvre [FuelEntryActivity] (lot M2). Icônes sur les
 * chiffres, les titres et chaque plein (0.13). Tous les pleins, rangés par mois repliables, avec
 * litres, dépense et consommation du mois (0.14, planche MobileTrajetsReplis).
 */
internal object FuelScreen {
    private val MONTH_TITLE = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.FRENCH)
    private val MONTH = DateTimeFormatter.ofPattern("LLLL", Locale.FRENCH)
    private const val ALERT_ICON_DP = 20

    fun create(inflater: LayoutInflater, parent: ViewGroup, actions: ScreenActions): View {
        val context = parent.context
        val content = content(inflater, parent, actions)
        return PendingViews.fab(content, R.string.fill_add) {
            actions.play(Sound.TAP)
            actions.open(Intent(context, FuelEntryActivity::class.java))
        }
    }

    private fun content(inflater: LayoutInflater, parent: ViewGroup, actions: ScreenActions): View {
        val context = parent.context
        val fills = SyncRead.fills(CopyStore.copy(context))
        val pending = Pending.of(ChangeQueue.open(context), ChangeKinds.FUEL_ENTRY, FuelEntryChange.serializer())
        if (fills.isEmpty() && pending.isEmpty()) return EmptyScreen.create(inflater, parent, Tab.FUEL, actions)
        val b = ScreenFuelBinding.inflate(inflater, parent, false)
        PendingViews.banner(b.pending)
        b.header.headerTitle.setText(Tab.FUEL.label)
        LinkViews.header(b.header, actions)
        alert(b, fills)
        val summary = FuelStats.summary(fills, LocalDate.now())
        stat(b.statAverage, R.string.fuel_average, summary.average?.let(Words::decimal), R.string.fuel_unit_use)
        stat(b.statMonth, R.string.fuel_month, Words.thousands(summary.monthSpend), R.string.fuel_unit_money)
        stat(b.statPrice, R.string.fuel_price, summary.pricePerLiter?.let(Words::thousands), R.string.fuel_unit_price)
        Icons.label(b.statAverage.statLabel, R.drawable.ic_vm_drop)
        Icons.label(b.statMonth.statLabel, R.drawable.ic_vm_coins)
        Icons.label(b.statPrice.statLabel, R.drawable.ic_vm_tank)
        Icons.lead(b.curveTitle, R.drawable.ic_vm_gauge_speed)
        b.curveCard.visibility = if (summary.curve.size >= 2) View.VISIBLE else View.GONE
        b.curveTitle.text = context.getString(R.string.fuel_curve, summary.curve.size)
        b.curve.show(summary.curve)
        b.fills.cardTitle.setText(R.string.fuel_fills)
        Icons.lead(b.fills.cardTitle, R.drawable.ic_vm_fuel)
        pending.forEach { (_, entry) ->
            val row =
                fill(
                    b.fills.cardRows,
                    inflater,
                    FillLine(FillData(0, entry.date, entry.km, entry.liters, entry.amount, entry.full), null),
                )
            row.fillUse.setText(R.string.pending_state)
            row.fillIcon.setImageResource(R.drawable.ic_vm_pending)
            Tones.text(row.fillUse, Tone.WARNING)
        }
        months(b, inflater, summary.lines, actions)
        listOf(b.stats, b.curveCard, b.fills.root).forEachIndexed { i, card -> card.rise(i) }
        return b.root
    }

    /** Alerte de consommation (0.19), si le réglage est ouvert. */
    private fun alert(b: ScreenFuelBinding, fills: List<FillData>) {
        val context = b.root.context
        val alert = FuelAlerts.of(fills, LocalDate.now())?.takeIf { AppPrefs(context).fuelAlert } ?: return
        b.fuelAlert.visibility = View.VISIBLE
        Icons.lead(b.fuelAlertTitle, R.drawable.ic_vm_fuel, ALERT_ICON_DP, R.color.vm_warning)
        val text = context.getString(
            R.string.fuel_alert_text,
            Words.decimal(alert.now),
            MONTH.format(alert.month),
            Words.decimal(alert.usual),
            alert.percent,
        )
        b.fuelAlertText.text = text
        b.fuelAlert.contentDescription = "${context.getString(R.string.fuel_alert_title)}. $text " +
            context.getString(R.string.fuel_alert_hints)
    }

    private fun stat(b: ViewStatBinding, label: Int, value: String?, unit: Int) {
        b.statLabel.setText(label)
        b.statValue.text = value ?: "—"
        b.statUnit.setText(unit)
    }

    /** Tous les pleins, rangés par mois repliables (0.14) ; le mois en cours ouvert la première fois. */
    private fun months(b: ScreenFuelBinding, inflater: LayoutInflater, lines: List<FillLine>, actions: ScreenActions) {
        val prefs = FoldPrefs(b.root.context)
        val current = "m:${LocalDate.now().withDayOfMonth(1)}"
        val fold = Fold(inflater, prefs.opened(FoldPrefs.FILLS) ?: setOf(current)) {
            actions.play(Sound.TAP)
            prefs.open(FoldPrefs.FILLS, it)
        }
        FuelMonths.of(lines).forEach { month ->
            val title = month.start?.let { MONTH_TITLE.format(it).replaceFirstChar { c -> c.uppercase() } } ?: "—"
            val value = if (month.amount > 0) "${Words.thousands(month.amount)} F" else ""
            fold.add(b.fills.cardRows, FoldRow(month.key, 0, title, FuelMonths.summary(month), value)) { body ->
                month.lines.forEach { fill(body, inflater, it) }
            }
        }
    }

    private fun fill(host: LinearLayout, inflater: LayoutInflater, line: FillLine): ItemFillBinding {
        val row = ItemFillBinding.inflate(inflater, host, true)
        val fill = line.fill
        val liters = if (fill.liters % 1.0 == 0.0) fill.liters.toInt().toString() else Words.decimal(fill.liters)
        row.fillMain.text =
            listOfNotNull("$liters L", fill.amount?.let { "${Words.thousands(it)} F" }).joinToString(" · ")
        val date = Words.date(fill.date)?.let(Words::dayMonth) ?: fill.date
        row.fillDetail.text = "$date · ${Words.thousands(fill.km)} km"
        row.fillUse.text = line.per100?.let { "${Words.decimal(it)} L/100" } ?: ""
        return row
    }
}
