package com.fasosoft.vera.feature.speed

import kotlin.math.roundToInt

/**
 * Décide quand alerter (F13) :
 * - vitesse au-dessus de la limite du profil actif plus la tolérance ;
 * - depuis au moins le délai réglé, pour ignorer les pics d'un instant ;
 * - puis un rappel à intervalle régulier tant que le dépassement dure ;
 * - retour sous la limite : l'alerte s'arrête, sans message.
 *
 * Les temps sont en millisecondes d'une horloge monotone (pas l'heure du jour).
 */
class SpeedAlertMonitor {
    sealed interface Event {
        /** Vera doit dire l'alerte ; [first] distingue la première alerte des rappels. */
        data class Alert(val speedKmh: Int, val limitKmh: Int, val first: Boolean) : Event

        /** Le dépassement est terminé : masquer l'alerte. */
        data object Cleared : Event
    }

    private var overSince: Long? = null
    private var lastAlertAt: Long? = null

    val isAlerting: Boolean get() = lastAlertAt != null

    fun onSpeed(speedKmh: Double, nowMillis: Long, settings: SpeedSettings): Event? {
        val limit = settings.activeProfile.limitKmh
        val over = settings.enabled && speedKmh > limit + settings.toleranceKmh
        return if (over) onOverLimit(speedKmh, limit, nowMillis, settings) else reset()
    }

    /** Signal GPS perdu, alertes coupées ou changement de profil : on repart de zéro. */
    fun reset(): Event? {
        val wasAlerting = isAlerting
        overSince = null
        lastAlertAt = null
        return if (wasAlerting) Event.Cleared else null
    }

    private fun onOverLimit(speedKmh: Double, limit: Int, nowMillis: Long, settings: SpeedSettings): Event? {
        val since = overSince ?: nowMillis.also { overSince = it }
        val last = lastAlertAt
        val delayElapsed = nowMillis - since >= settings.delaySeconds * MILLIS_PER_SECOND
        val reminderDue = last == null || nowMillis - last >= settings.reminderSeconds * MILLIS_PER_SECOND
        if (!delayElapsed || !reminderDue) return null
        lastAlertAt = nowMillis
        return Event.Alert(speedKmh.roundToInt(), limit, first = last == null)
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1_000L
    }
}
