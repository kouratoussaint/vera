package com.fasosoft.vera.service

import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.VeraSound
import com.fasosoft.vera.feature.followup.FuelStats
import com.fasosoft.vera.feature.obd.LowFuelWatch
import com.fasosoft.vera.feature.obd.ObdSpeech
import com.fasosoft.vera.support.DiagnosticLog
import com.fasosoft.vera.ui.home.HomeFacts
import com.fasosoft.vera.vehicle.VehicleState
import java.time.LocalDate

/**
 * Alerte de carburant bas (v0.17) : niveau lu par l'OBD, autonomie estimée avec la contenance
 * du réservoir (fiche du véhicule) et la consommation moyenne des pleins. Précédée du carillon.
 */
class FuelAlerts(private val signals: SignalledSpeech, private val speech: ObdSpeech) {
    private val watch = LowFuelWatch()

    fun onLevel(percent: Int?) {
        if (percent == null) return
        val followUp = VeraState.followUp.snapshot.value?.followUp
        val average = followUp?.let { FuelStats.summary(it.fuel, LocalDate.now()).average }
        val range = HomeFacts.range(percent, VehicleState.vehicle.value?.tankLiters, average)
        val warning = watch.onLevel(percent, range) ?: return
        DiagnosticLog.info(
            Area.OBD,
            "Carburant bas : ${warning.percent} %, autonomie ${warning.rangeKm ?: "inconnue"} km",
        )
        signals.say(VeraSound.REMINDER, speech.lowFuel(warning))
    }
}
