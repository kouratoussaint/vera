package com.fasosoft.vera.phone

import android.content.Context
import com.fasosoft.vera.core.support.AirTemp
import com.fasosoft.vera.core.support.CanAir
import com.fasosoft.vera.core.sync.AirData
import com.fasosoft.vera.core.sync.ChecksData
import com.fasosoft.vera.core.sync.EngineData
import com.fasosoft.vera.core.sync.FillData
import com.fasosoft.vera.core.sync.PaperData
import com.fasosoft.vera.core.sync.ProfileData
import com.fasosoft.vera.core.sync.SettingsData
import com.fasosoft.vera.core.sync.SpeedData
import com.fasosoft.vera.core.sync.TaskData
import com.fasosoft.vera.core.sync.TripData
import com.fasosoft.vera.core.sync.VehicleData
import com.fasosoft.vera.core.sync.VeraData
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.data.followup.doneHistory
import com.fasosoft.vera.data.followup.points
import com.fasosoft.vera.device.CarCan
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.followup.FollowUpPlanner
import com.fasosoft.vera.feature.followup.TripEntry
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.vehicle.Garages
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.runBlocking

private val HOUR = DateTimeFormatter.ofPattern("HH:mm")

/**
 * v0.70 (protocole 3, ADR 0043) : les données de Vera telles qu'elles partent vers le téléphone, pour
 * le véhicule actif. Lu dans le fil de la liaison ; les positions ne sont lues que si [places].
 */
internal object PhoneData {
    private const val F_ZERO = 32.0
    private const val F_PER_C = 1.8
    private const val TENTHS = 10.0

    fun read(context: Context, places: Boolean): VeraData {
        val preferences = VeraPreferences(context)
        val followUp = VeraState.followUp.snapshot.value?.followUp ?: FollowUp()
        val today = LocalDate.now()
        // v0.82 (demande 4) : historique des entretiens faits, depuis le carnet du véhicule actif
        val history = runBlocking { VeraState.followUp.doneHistory() }
        return VeraData(
            vehicle = vehicle(followUp),
            tasks = FollowUpPlanner.tasks(followUp, today).map { status ->
                val task = status.task
                TaskData(
                    task.id, task.name, task.intervalKm, task.intervalMonths, task.lastKm, task.lastDate?.toString(),
                    task.dueKm, task.dueDate?.toString(), status.remainingKm, status.remainingDays,
                    status.urgency.name, status.wear, history[task.id].orEmpty(),
                )
            },
            papers = FollowUpPlanner.deadlines(followUp, today).map {
                PaperData(
                    it.deadline.id,
                    it.deadline.name,
                    it.deadline.dueDate?.toString(),
                    it.remainingDays,
                    it.urgency.name,
                )
            },
            checks = ChecksData(
                preferences.checksDone?.toString(),
                com.fasosoft.vera.core.support.WeeklyChecks.due(preferences.checksDone, today),
                preferences.checksProblems,
            ),
            fills = followUp.fuel.map { FillData(it.id, it.date.toString(), it.km, it.liters, it.amount, it.full) },
            trips = VeraState.followUp.trips.value.map { trip(it, places) },
            engine = engine(),
            air = air(),
            settings = settings(preferences),
        )
    }

    private fun vehicle(followUp: FollowUp): VehicleData {
        val garage = Garages.garage.value
        return VehicleData(
            garage.vehicle.id,
            garage.vehicle.name,
            garage.driver.firstName,
            followUp.odometer.estimateKm,
            followUp.odometer.readingDate?.toString(),
            garage.vehicles.map { it.name },
            garage.drivers.map { it.firstName },
            // v0.78 (demande 2) : marque, modèle, année, carrosserie et couleur du véhicule actif
            garage.vehicle.make,
            garage.vehicle.model,
            garage.vehicle.year,
            garage.vehicle.body,
            garage.vehicle.color,
        )
    }

    private fun trip(entry: TripEntry, places: Boolean): TripData {
        val points = if (places && entry.id in VeraState.followUp.placedTrips.value) {
            runBlocking { VeraState.followUp.points(entry.id) }.map { it.latitude to it.longitude }
                .takeIf { it.isNotEmpty() }?.let(VeraData::points)
        } else {
            null
        }
        return TripData(
            entry.id, entry.date.toString(), entry.start.format(HOUR), entry.minutes, entry.km, entry.liters,
            entry.amount, null, entry.score, points, // v0.77 : plus de motif pro ou perso
        )
    }

    private fun engine(): EngineData {
        val snapshot = VeraState.obd.value.snapshot
        val readings = snapshot.readings
        return EngineData(
            snapshot.connected, readings?.coolantC, readings?.rpm, readings?.speedKmh, readings?.voltage,
            readings?.loadPercent, readings?.fuelLevelPercent, readings?.ambientC, readings?.intakeC,
            snapshot.codes, snapshot.milOn,
        )
    }

    private fun air(): AirData {
        val state = CanAir.read(CarCan.values.value) ?: return AirData()
        val temp = state.temperature
        return AirData(
            available = true,
            on = state.on,
            ac = state.ac,
            recycle = state.recycle,
            auto = state.auto,
            fan = state.fan,
            temperatureC = when (temp) {
                is AirTemp.Degrees -> temp.celsius
                is AirTemp.Fahrenheit -> Math.round((temp.fahrenheit - F_ZERO) / F_PER_C * TENTHS) / TENTHS
                else -> null
            },
            low = temp == AirTemp.Low,
            high = temp == AirTemp.High,
            frontDefrost = state.frontDefrost,
            rearDefrost = state.rearDefrost,
            outlets = state.outlets.orEmpty().map { it.name },
        )
    }

    private fun settings(preferences: VeraPreferences): SettingsData {
        val speed = VeraState.speedSettings.value
        return SettingsData(
            preferences.theme.name,
            SpeedData(
                speed.enabled,
                speed.activeProfileId,
                speed.profiles.map { ProfileData(it.id, it.name, it.limitKmh, it.alarmSeconds) },
                speed.toleranceKmh,
                speed.delaySeconds,
                speed.reminderSeconds,
            ),
            mapOf(
                // v1.1.2 : rappel de la ceinture, réglable depuis Vera Mobile
                "ceinture" to preferences.seatbeltReminder,
                "appels" to preferences.announceCalls,
                "clim" to preferences.announceAir,
                "bilan" to preferences.tripReportAuto,
                "controles" to preferences.checksReminder,
                "pause" to preferences.breakReminder,
            ),
            preferences.freeLayout,
        )
    }
}
