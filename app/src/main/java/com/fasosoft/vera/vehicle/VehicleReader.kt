package com.fasosoft.vera.vehicle

import android.os.SystemClock
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.data.followup.setOdometer
import com.fasosoft.vera.feature.obd.ObdClient
import com.fasosoft.vera.feature.obd.VehicleSheets
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.support.DiagnosticLog
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Lecture de la fiche du véhicule par l'OBD (F15) ; critère de la v1.1 : moins d'une minute. */
object VehicleReader {
    /** Lit, décode et enregistre la fiche ; renvoie les PID pris en charge. À appeler hors du fil principal. */
    suspend fun read(client: ObdClient): Set<Int> {
        VeraState.updateObd { it.copy(readingVehicle = true) }
        val started = SystemClock.elapsedRealtime()
        val reading = client.vehicle()
        val sheet = VehicleSheets.from(reading, LocalDate.now().year)
        val seconds = (SystemClock.elapsedRealtime() - started) / MILLIS_PER_SECOND
        DiagnosticLog.info(
            Area.OBD,
            "Fiche lue en $seconds s : ${sheet.make ?: "constructeur inconnu"}, ${sheet.supportedPids.size} PID",
        )
        withContext(Dispatchers.Main) {
            VehicleState.readSeconds = seconds.toInt()
            // Les saisies du conducteur (réservoir, plaque, huile…) restent après une relecture
            val typed = VehicleState.vehicle.value
            VehicleState.update(
                sheet.copy(
                    plate = typed?.plate,
                    tankLiters = typed?.tankLiters,
                    displacement = typed?.displacement,
                    oil = typed?.oil,
                    tires = typed?.tires,
                ),
            )
            // F18 : le compteur de la voiture remplace l'estimation par le GPS
            reading.odometerKm?.let { VeraState.followUp.setOdometer(it, LocalDate.now()) }
        }
        VeraState.updateObd { it.copy(readingVehicle = false) }
        return reading.supportedPids
    }

    private const val MILLIS_PER_SECOND = 1_000.0
}
