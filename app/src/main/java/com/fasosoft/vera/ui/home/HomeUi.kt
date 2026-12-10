package com.fasosoft.vera.ui.home

import com.fasosoft.vera.core.voice.VoiceStatus
import com.fasosoft.vera.feature.followup.DeadlineStatus
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.followup.FollowUpPlanner
import com.fasosoft.vera.feature.followup.FuelStats
import com.fasosoft.vera.feature.followup.TaskStatus
import com.fasosoft.vera.feature.followup.Urgency
import com.fasosoft.vera.feature.speed.SpeedSettings
import com.fasosoft.vera.service.GpsStatus
import com.fasosoft.vera.service.ObdStatus
import com.fasosoft.vera.service.ObdUiState
import com.fasosoft.vera.service.TripState
import com.fasosoft.vera.ui.views.OrbState
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** Un problème à régler depuis l'accueil, par ordre de priorité. */
enum class HomeNotice { LOCATION_PERMISSION, GPS_OFF, FRENCH_VOICE, BACKGROUND_LOCATION }

/**
 * Tout ce que l'accueil affiche, quel que soit le thème. Les maquettes ne changent que la mise en
 * page ; les valeurs viennent toutes de l'état réel de Vera.
 */
data class HomeUi(
    val now: LocalDateTime,
    val firstName: String,
    val speedKmh: Int?,
    val settings: SpeedSettings,
    val alerting: Boolean,
    val gps: GpsStatus,
    val obd: ObdUiState,
    val trip: TripState?,
    val followUp: FollowUp?,
    val tankLiters: Int?,
    val voice: VoiceStatus,
    val wakeWord: Boolean,
    val backgroundLocation: Boolean,
    val orb: OrbState,
) {
    val obdConnected: Boolean get() = obd.status == ObdStatus.CONNECTED
    val readings get() = obd.snapshot.readings?.takeIf { obdConnected }
    val today: LocalDate get() = now.toLocalDate()
    val limitKmh: Int get() = settings.activeProfile.limitKmh
    val alertKmh: Int get() = limitKmh + settings.toleranceKmh

    /** Problème le plus urgent à régler, ou `null` si tout va bien. */
    val notice: HomeNotice?
        get() = when {
            gps == GpsStatus.NO_PERMISSION -> HomeNotice.LOCATION_PERMISSION
            gps == GpsStatus.DISABLED -> HomeNotice.GPS_OFF
            voice == VoiceStatus.MISSING_FRENCH_VOICE -> HomeNotice.FRENCH_VOICE
            !backgroundLocation -> HomeNotice.BACKGROUND_LOCATION
            else -> null
        }

    /** Entretien le plus pressant dont l'échéance est connue. */
    val maintenance: TaskStatus? get() = followUp?.let { HomeFacts.nextTask(it, today) }

    /** Échéance administrative la plus proche dont la date est connue. */
    val deadline: DeadlineStatus? get() = followUp?.let { HomeFacts.nextDeadline(it, today) }

    /** Consommation moyenne de plein à plein, en L/100. */
    val averageL100: Double? get() = followUp?.let { FuelStats.summary(it.fuel, today).average }

    /** Autonomie estimée : niveau lu par l'OBD × réservoir ÷ consommation moyenne. */
    val rangeKm: Int? get() = HomeFacts.range(readings?.fuelLevelPercent, tankLiters, averageL100)
}

/** Calculs de l'accueil, sans Android. */
object HomeFacts {
    fun nextTask(followUp: FollowUp, today: LocalDate): TaskStatus? = FollowUpPlanner.tasks(followUp, today)
        .filter { it.urgency != Urgency.UNKNOWN }
        .minByOrNull { score(it) }

    fun nextDeadline(followUp: FollowUp, today: LocalDate): DeadlineStatus? =
        FollowUpPlanner.deadlines(followUp, today).filter {
            it.remainingDays != null
        }.minByOrNull { it.remainingDays!! }

    fun range(percent: Int?, tankLiters: Int?, averageL100: Double?): Int? {
        val liters = if (percent != null && tankLiters != null) percent / PERCENT * tankLiters else null
        return liters?.let { l -> averageL100?.takeIf { it > 0 }?.let { (l / it * HUNDRED_KM).roundToInt() } }
    }

    /** Jours depuis le dernier plein, s'il y en a un. */
    fun daysSinceFill(followUp: FollowUp?, today: LocalDate): Long? =
        followUp?.fuel?.maxByOrNull { it.date }?.let { ChronoUnit.DAYS.between(it.date, today) }

    /** Plus le score est petit, plus c'est pressant : un jour compte pour 40 km de route. */
    private fun score(status: TaskStatus): Double = listOfNotNull(
        status.remainingKm?.toDouble(),
        status.remainingDays?.let { it * KM_PER_DAY },
    ).minOrNull() ?: Double.MAX_VALUE

    private const val PERCENT = 100.0
    private const val HUNDRED_KM = 100.0
    private const val KM_PER_DAY = 40.0
}
