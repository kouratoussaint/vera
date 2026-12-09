package com.fasosoft.vera.data.followup

import android.content.Context
import androidx.core.content.edit
import com.fasosoft.vera.data.GarageFiles
import com.fasosoft.vera.feature.followup.Odometer
import java.time.LocalDate

/**
 * Garde le compteur estimé d'un véhicule : dernier relevé et distance GPS depuis. La distance arrive une fois par
 * seconde en roulant ; elle n'est écrite qu'à chaque [SAVE_EVERY_METERS] pour ménager la mémoire flash.
 */
class OdometerStore(context: Context, vehicleId: Int) {
    private val prefs = context.applicationContext.getSharedPreferences(
        GarageFiles.odometer(vehicleId),
        Context.MODE_PRIVATE,
    )
    private var unsavedMeters = 0.0

    fun load(): Odometer = Odometer(
        readingKm = prefs.getInt(KEY_KM, NONE).takeIf { it != NONE },
        readingDate = prefs.getLong(KEY_DAY, NONE.toLong()).takeIf { it != NONE.toLong() }?.let(LocalDate::ofEpochDay),
        gpsMeters = prefs.getFloat(KEY_GPS, 0f).toDouble(),
    )

    fun save(odometer: Odometer, force: Boolean = true) {
        if (!force && unsavedMeters < SAVE_EVERY_METERS) return
        unsavedMeters = 0.0
        prefs.edit {
            putInt(KEY_KM, odometer.readingKm ?: NONE)
            putLong(KEY_DAY, odometer.readingDate?.toEpochDay() ?: NONE.toLong())
            putFloat(KEY_GPS, odometer.gpsMeters.toFloat())
        }
    }

    fun added(meters: Double) {
        unsavedMeters += meters
    }

    private companion object {
        const val KEY_KM = "reading_km"
        const val KEY_DAY = "reading_day"
        const val KEY_GPS = "gps_meters"
        const val NONE = -1
        const val SAVE_EVERY_METERS = 200.0
    }
}
