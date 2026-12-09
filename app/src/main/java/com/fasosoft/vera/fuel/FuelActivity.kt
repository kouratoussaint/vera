package com.fasosoft.vera.fuel

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.databinding.ActivityFuelBinding
import com.fasosoft.vera.databinding.DialogFuelBinding
import com.fasosoft.vera.databinding.ItemFuelFillBinding
import com.fasosoft.vera.feature.followup.FuelFill
import com.fasosoft.vera.feature.followup.FuelSpeech
import com.fasosoft.vera.feature.followup.FuelStats
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.listening.VoiceKeys
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.NavRail
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * Carburant (F10) : pleins notés à l'arrêt, consommation calculée de plein complet à plein
 * complet, coût aux 100 km et dépenses du mois.
 */
class FuelActivity : ComponentActivity() {
    private lateinit var binding: ActivityFuelBinding
    private val repository get() = VeraState.followUp
    private val numbers = NumberFormat.getIntegerInstance(Locale.FRENCH)
    private val dates = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)
    private val rows = mutableListOf<View>()
    private val dialogTheme = android.R.style.Theme_Material_Dialog_Alert

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFuelBinding.inflate(layoutInflater)
        setContentView(binding.root)
        NavRail.bind(this, binding.rail, NavRail.Destination.FUEL)
        binding.add.setOnClickListener { showAddDialog() }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                repository.snapshot.filterNotNull().collect { render(it.followUp.fuel) }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (VoiceKeys.isVoiceKey(keyCode)) {
            ListeningActivity.open(this)
            return true
        }
        return super.onKeyDown(keyCode, event)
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
            summary.monthAmount?.let { getString(R.string.fuel_month_amount, month, numbers.format(it)) }
                ?: getString(R.string.fuel_month, month),
        ).joinToString("\n")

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
        row.delete.contentDescription = getString(R.string.cd_fuel_delete, date)
        row.delete.setOnClickListener {
            AlertDialog.Builder(this, dialogTheme)
                .setMessage(getString(R.string.fuel_delete_confirm, date))
                .setPositiveButton(R.string.fuel_delete) { _, _ -> repository.deleteFuel(fill.id) }
                .setNegativeButton(R.string.follow_up_cancel, null)
                .show()
        }
        binding.fills.addView(row.root)
        return row
    }

    private fun showAddDialog() {
        val view = DialogFuelBinding.inflate(layoutInflater)
        var date = LocalDate.now()
        repository.snapshot.value?.followUp?.odometer?.estimateKm?.let { view.km.setText(it.toString()) }
        view.date.text = getString(R.string.fuel_date, dates.format(date))
        view.date.setOnClickListener {
            DatePickerDialog(this, dialogTheme, { _, year, month, day ->
                date = LocalDate.of(year, month + 1, day)
                view.date.text = getString(R.string.fuel_date, dates.format(date))
            }, date.year, date.monthValue - 1, date.dayOfMonth).show()
        }
        AlertDialog.Builder(this, dialogTheme)
            .setTitle(R.string.fuel_dialog_title)
            .setView(view.root)
            .setPositiveButton(R.string.follow_up_save) { _, _ ->
                val km = view.km.text.toString().trim().toIntOrNull()?.takeIf { it in 1..MAX_KM }
                val liters = view.liters.text.toString().trim().replace(',', '.').toDoubleOrNull()
                    ?.takeIf { it in MIN_LITERS..MAX_LITERS }
                val amount = view.amount.text.toString().trim().toIntOrNull()?.takeIf { it > 0 }
                if (km != null && liters != null) {
                    repository.addFuel(
                        FuelFill(date = date, km = km, liters = liters, amount = amount, full = view.full.isChecked),
                    )
                }
            }
            .setNegativeButton(R.string.follow_up_cancel, null)
            .show()
    }

    private companion object {
        const val MAX_KM = 2_000_000
        const val MIN_LITERS = 0.5
        const val MAX_LITERS = 300.0
    }
}
