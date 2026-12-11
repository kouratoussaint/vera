package com.fasosoft.vera.fuel

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.os.Bundle
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.data.followup.saveFuel
import com.fasosoft.vera.databinding.ActivityFuelBinding
import com.fasosoft.vera.databinding.DialogFuelBinding
import com.fasosoft.vera.databinding.ItemFuelFillBinding
import com.fasosoft.vera.feature.followup.FuelFill
import com.fasosoft.vera.feature.followup.FuelSpeech
import com.fasosoft.vera.feature.followup.FuelStats
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.TypingGuard
import com.fasosoft.vera.ui.UndoBar
import com.fasosoft.vera.ui.VeraActivity
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * Carburant (F10) : pleins notés à l'arrêt, consommation calculée de plein complet à plein
 * complet, coût aux 100 km et dépenses du mois.
 */
class FuelActivity : VeraActivity() {
    private lateinit var binding: ActivityFuelBinding
    private val repository get() = VeraState.followUp
    private val numbers = NumberFormat.getIntegerInstance(Locale.FRENCH)
    private val dates = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)
    private val rows = mutableListOf<View>()
    private val undo by lazy { UndoBar(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFuelBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.dock.bind(this, DockView.Destination.CAR)
        binding.add.setOnClickListener { showDialog(null) }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                repository.snapshot.filterNotNull().collect { render(it.followUp.fuel) }
            }
        }
    }

    private fun render(fills: List<FuelFill>) {
        val summary = FuelStats.summary(fills, LocalDate.now())
        binding.average.text = summary.average?.let { getString(R.string.fuel_per_100, FuelSpeech.decimal(it)) }
            ?: getString(R.string.fuel_unknown)
        val month = FuelSpeech.decimal(summary.monthLiters)
        binding.details.text = listOfNotNull(
            getString(R.string.fuel_need_two).takeIf { summary.average == null },
            summary.last?.let { getString(R.string.fuel_last, FuelSpeech.decimal(it)) },
            summary.costPer100Km?.let { getString(R.string.fuel_cost, numbers.format(it.toInt())) },
            summary.averagePrice?.let { getString(R.string.fuel_average_price, numbers.format(it.roundToInt())) },
            summary.monthAmount?.let { getString(R.string.fuel_month_amount, month, numbers.format(it)) }
                ?: getString(R.string.fuel_month, month),
        ).joinToString("\n")
        binding.curve.setValues(FuelStats.curve(fills))

        rows.forEach(binding.fills::removeView)
        rows.clear()
        binding.empty.visibility = if (fills.isEmpty()) View.VISIBLE else View.GONE
        val consumptions = FuelStats.segments(fills).associate { it.endFillId to it.consumption }
        fills.sortedWith(compareByDescending<FuelFill> { it.km }.thenByDescending { it.date }).forEach { fill ->
            rows.add(row(fill, consumptions[fill.id]).root)
        }
    }

    private fun row(fill: FuelFill, consumption: Double?): ItemFuelFillBinding {
        val row = ItemFuelFillBinding.inflate(layoutInflater, binding.fills, false)
        val date = dates.format(fill.date)
        row.title.text = getString(R.string.fuel_row_title, date, numbers.format(fill.km))
        row.details.text = listOfNotNull(
            getString(R.string.fuel_row_liters, FuelSpeech.decimal(fill.liters)),
            fill.amount?.let { getString(R.string.fuel_row_amount, numbers.format(it)) },
            fill.amount?.let { getString(R.string.fuel_row_price, numbers.format((it / fill.liters).toInt())) },
            getString(if (fill.full) R.string.fuel_row_full else R.string.fuel_row_partial),
        ).joinToString(" · ")
        consumption?.let {
            row.consumption.text = getString(R.string.fuel_row_consumption, FuelSpeech.decimal(it))
            row.consumption.visibility = View.VISIBLE
        }
        row.edit.contentDescription = getString(R.string.cd_fuel_edit, date)
        row.edit.setOnClickListener { showDialog(fill) }
        // v0.44 : supprimé tout de suite, « Annuler » le remet pendant cinq secondes
        row.delete.contentDescription = getString(R.string.cd_fuel_delete, date)
        row.delete.setOnClickListener {
            repository.deleteFuel(fill.id)
            undo.show(getString(R.string.fuel_deleted, date)) { repository.saveFuel(fill) }
        }
        binding.fills.addView(row.root)
        return row
    }

    /** Nouveau plein, ou v0.44 : plein [editing] à corriger, champs déjà remplis. */
    private fun showDialog(editing: FuelFill?) {
        val view = DialogFuelBinding.inflate(layoutInflater)
        var date = editing?.date ?: LocalDate.now()
        (editing?.km ?: repository.snapshot.value?.followUp?.odometer?.estimateKm)
            ?.let { view.km.setText(it.toString()) }
        editing?.let { fill ->
            view.liters.setText(fill.liters.toString().replace('.', ',').removeSuffix(",0"))
            fill.amount?.let { view.amount.setText(it.toString()) }
            view.full.isChecked = fill.full
        }
        view.date.text = getString(R.string.fuel_date, dates.format(date))
        view.date.setOnClickListener {
            DatePickerDialog(this, { _, year, month, day ->
                date = LocalDate.of(year, month + 1, day)
                view.date.text = getString(R.string.fuel_date, dates.format(date))
            }, date.year, date.monthValue - 1, date.dayOfMonth).show()
        }
        val builder = AlertDialog.Builder(this)
            .setTitle(if (editing == null) R.string.fuel_dialog_title else R.string.fuel_edit_title)
            .setView(view.root)
            .setPositiveButton(R.string.follow_up_save) { _, _ ->
                val km = view.km.text.toString().trim().toIntOrNull()?.takeIf { it in 1..MAX_KM }
                val liters = view.liters.text.toString().trim().replace(',', '.').toDoubleOrNull()
                    ?.takeIf { it in MIN_LITERS..MAX_LITERS }
                val amount = view.amount.text.toString().trim().toIntOrNull()?.takeIf { it > 0 }
                if (km != null && liters != null) {
                    val fill =
                        FuelFill(date = date, km = km, liters = liters, amount = amount, full = view.full.isChecked)
                    if (editing == null) repository.addFuel(fill) else repository.saveFuel(fill.copy(id = editing.id))
                }
            }
            .setNegativeButton(R.string.follow_up_cancel, null)
        TypingGuard.show(this, builder)
    }

    private companion object {
        const val MAX_KM = 2_000_000
        const val MIN_LITERS = 0.5
        const val MAX_LITERS = 300.0
    }
}
