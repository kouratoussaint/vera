package com.fasosoft.vera.vehicle

import android.app.AlertDialog
import android.text.InputType
import android.widget.ImageView
import android.widget.Toast
import com.fasosoft.vera.R
import com.fasosoft.vera.data.followup.setOdometer
import com.fasosoft.vera.databinding.DialogTextBinding
import com.fasosoft.vera.feature.obd.VehicleSheet
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.QrCodes
import com.fasosoft.vera.ui.TypingGuard
import com.fasosoft.vera.ui.VeraActivity
import java.time.LocalDate

/**
 * Corrections de la fiche depuis « Mon véhicule » (fiche et santé) : chaque ligne touchée ouvre
 * une saisie. Ce que l'OBD lit (VIN, protocole, capteurs) ne se corrige pas à la main.
 */
class SheetEditor(private val activity: VeraActivity) {
    private val sheet get() = VehicleState.vehicle.value ?: VehicleSheet()

    fun edit(field: SheetField) = when (field) {
        SheetField.VIN, SheetField.PROTOCOL, SheetField.SENSORS ->
            Toast.makeText(activity, R.string.sheet_read_only, Toast.LENGTH_LONG).show()
        SheetField.MAKE -> text(R.string.sheet_edit_make, sheet.make) { VehicleState.update(sheet.copy(make = it)) }
        SheetField.YEAR -> number(R.string.sheet_edit_year, sheet.modelYear) {
            VehicleState.update(sheet.copy(modelYear = it))
        }
        SheetField.FUEL -> text(R.string.sheet_edit_fuel, sheet.fuel) { VehicleState.update(sheet.copy(fuel = it)) }
        SheetField.ODOMETER -> number(
            R.string.follow_up_odometer_dialog,
            VeraState.followUp.snapshot.value?.followUp?.odometer?.estimateKm,
        ) {
            VeraState.followUp.setOdometer(it, LocalDate.now())
        }
        SheetField.TANK -> number(R.string.sheet_edit_tank, sheet.tankLiters) {
            VehicleState.update(sheet.copy(tankLiters = it))
        }
        SheetField.PLATE -> text(R.string.sheet_edit_plate, sheet.plate) {
            VehicleState.update(sheet.copy(plate = it?.uppercase()))
        }
        SheetField.DISPLACEMENT -> text(R.string.sheet_edit_displacement, sheet.displacement) {
            VehicleState.update(sheet.copy(displacement = it))
        }
        SheetField.OIL -> text(R.string.sheet_edit_oil, sheet.oil) { VehicleState.update(sheet.copy(oil = it)) }
        SheetField.TIRES -> text(R.string.sheet_edit_tires, sheet.tires) { VehicleState.update(sheet.copy(tires = it)) }
    }

    /** QR code de la fiche, à scanner avec un téléphone (F20). */
    fun showQr(onSaveFile: () -> Unit) {
        val image = ImageView(activity).apply { setImageBitmap(QrCodes.bitmap(sheet.toJson(), QR_SIZE)) }
        AlertDialog.Builder(activity)
            .setTitle(R.string.health_export)
            .setView(image)
            .setPositiveButton(R.string.vehicle_export) { _, _ -> onSaveFile() }
            .setNegativeButton(R.string.follow_up_cancel, null)
            .show()
    }

    private fun text(title: Int, current: String?, onSave: (String?) -> Unit) =
        ask(title, current, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS) {
            onSave(it.ifBlank { null })
        }

    private fun number(title: Int, current: Int?, onSave: (Int) -> Unit) =
        ask(title, current?.toString(), InputType.TYPE_CLASS_NUMBER) { value ->
            value.filter(Char::isDigit).toIntOrNull()?.takeIf { it > 0 }?.let(onSave)
        }

    private fun ask(title: Int, current: String?, type: Int, onSave: (String) -> Unit) {
        val view = DialogTextBinding.inflate(activity.layoutInflater)
        view.text.inputType = type
        view.text.filters = arrayOf(android.text.InputFilter.LengthFilter(MAX_LENGTH))
        view.text.setText(current.orEmpty())
        val builder = AlertDialog.Builder(activity)
            .setTitle(title)
            .setView(view.root)
            .setPositiveButton(R.string.follow_up_save) { _, _ -> onSave(view.text.text.toString().trim()) }
            .setNegativeButton(R.string.follow_up_cancel, null)
        TypingGuard.show(activity, builder)
    }

    private companion object {
        const val QR_SIZE = 480
        const val MAX_LENGTH = 32
    }
}
