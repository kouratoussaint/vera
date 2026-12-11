package com.fasosoft.vera.feature.assistant.trip

import com.fasosoft.vera.feature.assistant.pro.EcoSummary
import java.time.LocalDateTime
import kotlin.math.roundToInt

/**
 * Bilan d'un trajet terminé (v0.55), montré à l'écran à l'arrivée : distance, durée, carburant,
 * alertes de vitesse et conduite. Gardé en mémoire seulement (le carnet garde déjà distance,
 * durée et carburant) ; aucune position.
 */
data class TripReport(
    val endedAt: LocalDateTime,
    val km: Double,
    val minutes: Int,
    val liters: Double? = null,
    val amount: Int? = null,
    val speedAlerts: Int = 0,
    val eco: EcoSummary = EcoSummary(),
) {
    /** Note sur 10 : un point de moins par geste brusque, deux par alerte de vitesse. */
    val score: Int get() = (MAX_SCORE - eco.total - speedAlerts * SPEED_PENALTY).coerceIn(0, MAX_SCORE)

    /** Vitesse moyenne, si le trajet a duré au moins une minute. */
    val averageKmh: Int? get() = minutes.takeIf { it > 0 }?.let { (km * MINUTES_PER_HOUR / it).roundToInt() }

    /** Le bilan reste sur l'accueil pendant [SHOWN_MINUTES] après l'arrivée. */
    fun recent(now: LocalDateTime): Boolean = !now.isAfter(endedAt.plusMinutes(SHOWN_MINUTES))

    companion object {
        const val MAX_SCORE = 10
        const val SPEED_PENALTY = 2
        const val SHOWN_MINUTES = 30L
        private const val MINUTES_PER_HOUR = 60.0
    }
}
