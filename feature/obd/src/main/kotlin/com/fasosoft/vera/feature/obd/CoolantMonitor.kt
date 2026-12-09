package com.fasosoft.vera.feature.obd

/**
 * Surveille la température du moteur : alerte au-delà de [HOT_C], rappel toutes les [REMINDER_MS]
 * tant que ça dure, fin de l'alerte sans message sous [COOL_C] (hystérésis).
 * Temps en millisecondes d'une horloge monotone.
 */
class CoolantMonitor {
    sealed interface Event {
        data class Hot(val temperatureC: Int) : Event

        data object Cleared : Event
    }

    private var lastAlertAt: Long? = null

    fun onTemperature(temperatureC: Int, nowMillis: Long): Event? {
        val last = lastAlertAt
        return when {
            temperatureC >= HOT_C && (last == null || nowMillis - last >= REMINDER_MS) -> {
                lastAlertAt = nowMillis
                Event.Hot(temperatureC)
            }
            temperatureC < COOL_C && last != null -> {
                lastAlertAt = null
                Event.Cleared
            }
            else -> null
        }
    }

    companion object {
        const val HOT_C = 105
        const val COOL_C = 100
        const val REMINDER_MS = 60_000L
    }
}
