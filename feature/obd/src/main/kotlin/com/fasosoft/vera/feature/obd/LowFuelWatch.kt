package com.fasosoft.vera.feature.obd

/**
 * Alerte de carburant bas (v0.17) : réservoir sous [LOW_PERCENT] ou autonomie estimée sous
 * [LOW_RANGE_KM]. Le niveau lu par l'OBD bouge avec les virages : il faut [CONFIRMATIONS] relevés
 * bas de suite. Une seule alerte par réservoir : elle se réarme au-dessus de [REARM_PERCENT].
 */
class LowFuelWatch {
    /** Niveau en pourcentage et autonomie estimée en kilomètres (null si inconnue). */
    data class Warning(val percent: Int, val rangeKm: Int?)

    private var lowReadings = 0
    private var warned = false

    /** Nouveau relevé ; renvoie l'alerte à dire, ou null. [rangeKm] : autonomie estimée, si connue. */
    fun onLevel(percent: Int?, rangeKm: Int?): Warning? {
        if (percent == null) return null
        val low = percent < LOW_PERCENT || (rangeKm != null && rangeKm < LOW_RANGE_KM)
        if (low) {
            lowReadings++
        } else {
            lowReadings = 0
            if (percent >= REARM_PERCENT) warned = false
        }
        val due = low && !warned && lowReadings >= CONFIRMATIONS
        if (due) warned = true
        return if (due) Warning(percent, rangeKm) else null
    }

    companion object {
        const val LOW_PERCENT = 15
        const val LOW_RANGE_KM = 50
        const val REARM_PERCENT = 25
        const val CONFIRMATIONS = 3
    }
}
