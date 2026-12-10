package com.fasosoft.vera.feature.speed

import kotlin.math.roundToInt

/**
 * Décide quand alerter (F13, v0.38) :
 * - vitesse au-dessus de la limite du profil actif plus la tolérance ;
 * - depuis au moins le délai réglé, pour ignorer les pics d'un instant ;
 * - alors le signal sonne en boucle, jusqu'au retour sous le seuil ou au plus pendant la durée du
 *   profil (45 s en ville, 1 min sur route, 1 min 30 sur autoroute par défaut) ;
 * - passé cette durée, un rappel à intervalle régulier tant que le dépassement dure ;
 * - retour sous le seuil : tout s'arrête, sans message.
 *
 * Les temps sont en millisecondes d'une horloge monotone (pas l'heure du jour).
 */
class SpeedAlertMonitor {
    sealed interface Event {
        /**
         * Vera doit alerter ; [first] : début du dépassement, le signal part en boucle pendant
         * [loopSeconds] au plus ; sinon un rappel, signal et phrase une fois.
         */
        data class Alert(val speedKmh: Int, val limitKmh: Int, val first: Boolean, val loopSeconds: Int = 0) : Event

        /** La boucle a duré son temps : le signal s'arrête, les rappels prennent le relais. */
        data object LoopEnded : Event

        /** Le dépassement est terminé : arrêter le signal et masquer l'alerte. */
        data object Cleared : Event
    }

    private var overSince: Long? = null
    private var loopStartedAt: Long? = null
    private var lastReminderAt: Long? = null

    val isAlerting: Boolean get() = loopStartedAt != null

    /** Vrai tant que le signal doit sonner en boucle. */
    val isLooping: Boolean get() = loopStartedAt != null && lastReminderAt == null

    fun onSpeed(speedKmh: Double, nowMillis: Long, settings: SpeedSettings): Event? {
        val limit = settings.activeProfile.limitKmh
        val over = settings.enabled && speedKmh > limit + settings.toleranceKmh
        return if (over) onOverLimit(speedKmh.roundToInt(), limit, nowMillis, settings) else reset()
    }

    /** Signal GPS perdu, alertes coupées ou changement de profil : on repart de zéro. */
    fun reset(): Event? {
        val wasAlerting = isAlerting
        overSince = null
        loopStartedAt = null
        lastReminderAt = null
        return if (wasAlerting) Event.Cleared else null
    }

    private fun onOverLimit(speed: Int, limit: Int, nowMillis: Long, settings: SpeedSettings): Event? {
        val since = overSince ?: nowMillis.also { overSince = it }
        val loopSeconds = settings.alarmSeconds()
        val started = loopStartedAt
        val reminded = lastReminderAt
        return when {
            nowMillis - since < settings.delaySeconds * MILLIS_PER_SECOND -> null
            started == null -> {
                loopStartedAt = nowMillis
                Event.Alert(speed, limit, first = true, loopSeconds = loopSeconds)
            }
            reminded == null && nowMillis - started >= loopSeconds * MILLIS_PER_SECOND -> {
                lastReminderAt = nowMillis
                Event.LoopEnded
            }
            reminded != null && nowMillis - reminded >= settings.reminderSeconds * MILLIS_PER_SECOND -> {
                lastReminderAt = nowMillis
                Event.Alert(speed, limit, first = false)
            }
            else -> null
        }
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1_000L
    }
}
