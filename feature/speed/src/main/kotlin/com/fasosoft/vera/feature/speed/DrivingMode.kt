package com.fasosoft.vera.feature.speed

/**
 * Mode conduite (F27) : écran simplifié dès que la voiture roule à [ENTER_KMH] ou plus, et retour à
 * l'écran complet seulement après [EXIT_DELAY_MS] sous [EXIT_KMH] (ou sans vitesse), pour ne pas
 * clignoter aux feux et dans les embouteillages. Temps en millisecondes d'une horloge monotone.
 */
class DrivingMode {
    private var driving = false
    private var slowSince: Long? = null

    fun onSpeed(speedKmh: Int?, nowMillis: Long): Boolean {
        val speed = speedKmh ?: 0
        when {
            speed >= ENTER_KMH -> {
                driving = true
                slowSince = null
            }
            driving && speed < EXIT_KMH -> {
                val since = slowSince ?: nowMillis.also { slowSince = it }
                if (nowMillis - since >= EXIT_DELAY_MS) driving = false
            }
            else -> slowSince = null
        }
        return driving
    }

    companion object {
        const val ENTER_KMH = 10
        const val EXIT_KMH = 5
        const val EXIT_DELAY_MS = 15_000L
    }
}
