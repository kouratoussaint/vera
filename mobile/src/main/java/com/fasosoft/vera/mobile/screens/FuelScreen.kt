package com.fasosoft.vera.mobile.screens

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.FillLine
import com.fasosoft.vera.mobile.data.FuelStats
import com.fasosoft.vera.mobile.data.Words
import com.fasosoft.vera.mobile.databinding.ItemFillBinding
import com.fasosoft.vera.mobile.databinding.ScreenFuelBinding
import com.fasosoft.vera.mobile.databinding.ViewStatBinding
import com.fasosoft.vera.mobile.motion.rise
import com.fasosoft.vera.mobile.ui.Tab
import java.time.LocalDate

/**
 * Carburant (maquette MobileCarburant) : consommation moyenne, dépense du mois, prix moyen du
 * litre, courbe des 12 derniers pleins mesurés, puis la liste des pleins. « Ajouter un plein »
 * arrive au lot M2.
 */
internal object FuelScreen {
    private const val FILLS_SHOWN = 30

    fun create(inflater: LayoutInflater, parent: ViewGroup, actions: ScreenActions): View {
        val context = parent.context
        val fills = SyncRead.fills(CopyStore.copy(context))
        if (fills.isEmpty()) return EmptyScreen.create(inflater, parent, Tab.FUEL, actions)
        val b = ScreenFuelBinding.inflate(inflater, parent, false)
        b.header.headerTitle.setText(Tab.FUEL.label)
        LinkViews.header(b.header, actions)
        val summary = FuelStats.summary(fills, LocalDate.now())
        stat(b.statAverage, R.string.fuel_average, summary.average?.let(Words::decimal), R.string.fuel_unit_use)
        stat(b.statMonth, R.string.fuel_month, Words.thousands(summary.monthSpend), R.string.fuel_unit_money)
        stat(b.statPrice, R.string.fuel_price, summary.pricePerLiter?.let(Words::thousands), R.string.fuel_unit_price)
        b.curveCard.visibility = if (summary.curve.size >= 2) View.VISIBLE else View.GONE
        b.curveTitle.text = context.getString(R.string.fuel_curve, summary.curve.size)
        b.curve.show(summary.curve)
        b.fills.cardTitle.setText(R.string.fuel_fills)
        summary.lines.take(FILLS_SHOWN).forEach { fill(b, inflater, it) }
        listOf(b.stats, b.curveCard, b.fills.root).forEachIndexed { i, card -> card.rise(i) }
        return b.root
    }

    private fun stat(b: ViewStatBinding, label: Int, value: String?, unit: Int) {
        b.statLabel.setText(label)
        b.statValue.text = value ?: "—"
        b.statUnit.setText(unit)
    }

    private fun fill(b: ScreenFuelBinding, inflater: LayoutInflater, line: FillLine) {
        val row = ItemFillBinding.inflate(inflater, b.fills.cardRows, true)
        val fill = line.fill
        val liters = if (fill.liters % 1.0 == 0.0) fill.liters.toInt().toString() else Words.decimal(fill.liters)
        row.fillMain.text =
            listOfNotNull("$liters L", fill.amount?.let { "${Words.thousands(it)} F" }).joinToString(" · ")
        val date = Words.date(fill.date)?.let(Words::dayMonth) ?: fill.date
        row.fillDetail.text = "$date · ${Words.thousands(fill.km)} km"
        row.fillUse.text = line.per100?.let { "${Words.decimal(it)} L/100" } ?: ""
    }
}
