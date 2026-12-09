package com.fasosoft.vera.vehicle

import android.content.Context
import androidx.core.content.edit
import com.fasosoft.vera.feature.obd.VehicleSheet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Fiche du véhicule (F15) : gardée sur l'appareil, partagée entre le service et les écrans. */
object VehicleState {
    private val sheet = MutableStateFlow<VehicleSheet?>(null)
    private lateinit var appContext: Context

    /** `null` tant que la fiche n'a été ni lue par l'OBD ni importée. */
    val vehicle: StateFlow<VehicleSheet?> = sheet.asStateFlow()

    fun init(context: Context) {
        appContext = context.applicationContext
        sheet.value = prefs().getString(KEY, null)?.let(VehicleSheet::fromJson)
    }

    fun update(value: VehicleSheet) {
        prefs().edit { putString(KEY, value.toJson()) }
        sheet.value = value
    }

    private fun prefs() = appContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private const val FILE = "vera_vehicle"
    private const val KEY = "sheet"
}
