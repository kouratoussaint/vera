package com.fasosoft.vera.mobile.screens

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.fasosoft.vera.core.sync.ChangeKinds
import com.fasosoft.vera.core.sync.FillData
import com.fasosoft.vera.core.sync.FuelEntryChange
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.FuelEntryActivity
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.changes.ChangeQueue
import com.fasosoft.vera.mobile.changes.Pending
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.FillLine
import com.fasosoft.vera.mobile.data.FuelStats
import com.fasosoft.vera.mobile.data.Tone
import com.fasosoft.vera.mobile.data.Words
import com.fasosoft.vera.mobile.databinding.ItemFillBinding
import com.fasosoft.vera.mobile.databinding.ScreenFuelBinding
import com.fasosoft.vera.mobile.databinding.ViewStatBinding
import com.fasosoft.vera.mobile.motion.rise
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Icons
import com.fasosoft.vera.mobile.ui.Tab
import com.fasosoft.vera.mobile.ui.Tones
import java.time.LocalDate

/**
 * Carburant (maquette MobileCarburant) : consommation moyenne, dépense du mois, prix moyen du
 * litre, courbe des 12 derniers pleins mesurés, puis la liste des pleins (ceux saisis ici « en
 * attente » en tête). « Ajouter un plein » ouvre [FuelEntryActivity] (lot M2). Icônes sur les
 * chiffres, les titres et chaque plein (0.13).
 */
internal object FuelScreen {
    private const val FILLS_SHOWN = 30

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
                    b,
                    inflater,
                    FillLine(FillData(0, entry.date, entry.km, entry.liters, entry.amount, entry.full), null),
                )
            row.fillUse.setText(R.string.pending_state)
            row.fillIcon.setImageResource(R.drawable.ic_vm_pending)
            Tones.text(row.fillUse, Tone.WARNING)
        }
        summary.lines.take(FILLS_SHOWN).forEach { fill(b, inflater, it) }
        listOf(b.stats, b.curveCard, b.fills.root).forEachIndexed { i, card -> card.rise(i) }
        return b.root
    }

    private fun stat(b: ViewStatBinding, label: Int, value: String?, unit: Int) {
        b.statLabel.setText(label)
        b.statValue.text = value ?: "—"
        b.statUnit.setText(unit)
    }

    private fun fill(b: ScreenFuelBinding, inflater: LayoutInflater, line: FillLine): ItemFillBinding {
        val row = ItemFillBinding.inflate(inflater, b.fills.cardRows, true)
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
