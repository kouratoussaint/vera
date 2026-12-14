package com.fasosoft.vera.vehicle

import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.databinding.ActivityGarageBinding
import com.fasosoft.vera.databinding.DialogTextBinding
import com.fasosoft.vera.databinding.ItemGarageEntryBinding
import com.fasosoft.vera.feature.followup.Garage
import com.fasosoft.vera.feature.followup.addDriver
import com.fasosoft.vera.feature.followup.removeDriver
import com.fasosoft.vera.feature.followup.renameDriver
import com.fasosoft.vera.feature.followup.selectDriver
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.TypingGuard
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.stateColor
import kotlinx.coroutines.launch

/** Une ligne de l'écran : véhicule ou conducteur. */
private data class GarageRow(val id: Int, val title: String, val detail: String, val active: Boolean, val name: String)

/**
 * Véhicules et conducteurs (F19). Toucher une carte la choisit ; chaque véhicule a son carnet,
 * son compteur et sa fiche, chaque conducteur son prénom et ses seuils de vitesse.
 */
class GarageActivity : VeraActivity() {
    private lateinit var binding: ActivityGarageBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGarageBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.dock.bind(this, DockView.Destination.SETTINGS)
        binding.addVehicle.setOnClickListener {
            ask(R.string.garage_add_vehicle, "") { name ->
                val fallback = getString(R.string.garage_vehicle_number, Garages.garage.value.vehicles.size + 1)
                Garages.update { it.addVehicle(name.ifBlank { fallback }) }
            }
        }
        binding.addDriver.setOnClickListener {
            ask(R.string.garage_add_driver, "") { name -> Garages.update { it.addDriver(name) } }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { Garages.garage.collect(::render) }
        }
    }

    private fun render(garage: Garage) {
        binding.addVehicle.visibility = if (garage.canAddVehicle) View.VISIBLE else View.GONE
        binding.addDriver.visibility = if (garage.canAddDriver) View.VISIBLE else View.GONE
        val vehicles = garage.vehicles.map { vehicle ->
            // v0.78 : marque, modèle, année, carrosserie, couleur, puis le VIN
            val vin = vehicle.vin?.let { getString(R.string.garage_vin, it) } ?: getString(R.string.garage_no_vin)
            val detail = listOf(VehicleLookDialog.summary(this, vehicle), vin).filter {
                it.isNotEmpty()
            }.joinToString(" · ")
            GarageRow(vehicle.id, vehicle.name, detail, vehicle.id == garage.activeVehicleId, vehicle.name)
        }
        val drivers = garage.drivers.map { driver ->
            val title = driver.firstName.ifBlank { getString(R.string.garage_driver_number, driver.id) }
            GarageRow(driver.id, title, "", driver.id == garage.activeDriverId, driver.firstName)
        }
        fill(binding.vehicles, vehicles, removable = vehicles.size > 1, vehicle = true)
        fill(binding.drivers, drivers, removable = drivers.size > 1, vehicle = false)
    }

    private fun fill(column: LinearLayout, rows: List<GarageRow>, removable: Boolean, vehicle: Boolean) {
        column.removeAllViews()
        rows.forEach { row ->
            val item = ItemGarageEntryBinding.inflate(layoutInflater, column, false)
            item.title.text = row.title
            val state = getString(if (row.active) R.string.garage_active else R.string.garage_choose)
            item.value.text = listOf(state, row.detail).filter { it.isNotEmpty() }.joinToString(" · ")
            item.value.stateColor(if (row.active) R.attr.veraPositive else R.attr.veraTextSecondary)
            item.select.setOnClickListener { select(row.id, vehicle) }
            item.rename.setOnClickListener {
                val title = if (vehicle) R.string.garage_rename_vehicle else R.string.garage_rename_driver
                ask(title, row.name) { name ->
                    Garages.update { if (vehicle) it.renameVehicle(row.id, name) else it.renameDriver(row.id, name) }
                }
            }
            item.details.visibility = if (vehicle) View.VISIBLE else View.GONE
            item.details.setOnClickListener {
                Garages.garage.value.vehicles.firstOrNull { it.id == row.id }?.let { VehicleLookDialog.show(this, it) }
            }
            item.remove.visibility = if (removable) View.VISIBLE else View.GONE
            item.remove.setOnClickListener { confirmRemove(row, vehicle) }
            column.addView(item.root)
        }
    }

    private fun select(id: Int, vehicle: Boolean) =
        Garages.update { if (vehicle) it.selectVehicle(id) else it.selectDriver(id) }

    private fun confirmRemove(row: GarageRow, vehicle: Boolean) {
        val message = if (vehicle) R.string.garage_remove_vehicle_confirm else R.string.garage_remove_driver_confirm
        AlertDialog.Builder(this)
            .setMessage(getString(message, row.title))
            .setPositiveButton(R.string.garage_remove) { _, _ ->
                Garages.update { if (vehicle) it.removeVehicle(row.id) else it.removeDriver(row.id) }
            }
            .setNegativeButton(R.string.follow_up_cancel, null)
            .show()
    }

    private fun ask(title: Int, current: String, onSave: (String) -> Unit) {
        val view = DialogTextBinding.inflate(layoutInflater)
        view.text.setText(current)
        val builder = AlertDialog.Builder(this)
            .setTitle(title)
            .setView(view.root)
            .setPositiveButton(R.string.follow_up_save) { _, _ -> onSave(view.text.text.toString()) }
            .setNegativeButton(R.string.follow_up_cancel, null)
        TypingGuard.show(this, builder)
    }
}
