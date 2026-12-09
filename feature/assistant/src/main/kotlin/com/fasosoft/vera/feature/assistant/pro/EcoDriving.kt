package com.fasosoft.vera.feature.assistant.pro

/** Bilan d'éco-conduite d'un trajet : événements comptés une fois chacun. */
data class EcoSummary(val hardAccelerations: Int = 0, val hardBrakings: Int = 0, val highRevs: Int = 0) {
    val total: Int get() = hardAccelerations + hardBrakings + highRevs
}

/**
 * Éco-conduite (F23) : compte les accélérations et freinages brusques d'après la vitesse GPS
 * (une mesure par seconde environ) et les montées en régime lues par l'OBD. Chaque épisode
 * compte une fois : il faut revenir à une conduite douce avant d'en compter un autre. Temps en
 * millisecondes d'une horloge monotone ; aucune position n'est gardée.
 */
class EcoDriving {
    private var lastKmh: Double? = null
    private var lastAt: Long? = null
    private var accelerating = false
    private var braking = false
    private var revving = false
    private var summary = EcoSummary()

    /** Bilan du trajet en cours, sans le remettre à zéro. */
    val current: EcoSummary @Synchronized get() = summary

    @Synchronized
    fun onSpeed(kmh: Double, nowMillis: Long) {
        accelerationSince(kmh, nowMillis)?.let(::count)
        lastKmh = kmh
        lastAt = nowMillis
    }

    @Synchronized
    fun onRpm(rpm: Int?) {
        rpm ?: return
        if (rpm >= HIGH_RPM && !revving) summary = summary.copy(highRevs = summary.highRevs + 1)
        revving = rpm >= CALM_RPM
    }

    /** Signal GPS perdu : la prochaine mesure ne se compare pas à l'ancienne. */
    @Synchronized
    fun onSignalLost() {
        lastKmh = null
        lastAt = null
    }

    /** Accélération en m/s² depuis la mesure précédente, ou `null` si elle n'est pas comparable. */
    private fun accelerationSince(kmh: Double, nowMillis: Long): Double? {
        val previousKmh = lastKmh
        val previousAt = lastAt
        if (previousKmh == null || previousAt == null) return null
        val elapsed = nowMillis - previousAt
        val acceleration = (kmh - previousKmh) / KMH_PER_MS / (elapsed / MILLIS_PER_SECOND)
        // Mesures trop proches ou trop espacées, ou saut impossible pour une voiture : GPS faussé
        return acceleration.takeIf { elapsed in MIN_GAP_MS..MAX_GAP_MS && kotlin.math.abs(it) <= GLITCH_MS2 }
    }

    private fun count(acceleration: Double) {
        if (acceleration >= HARD_ACCELERATION_MS2 && !accelerating) {
            summary = summary.copy(hardAccelerations = summary.hardAccelerations + 1)
        }
        if (acceleration <= -HARD_BRAKING_MS2 && !braking) {
            summary = summary.copy(hardBrakings = summary.hardBrakings + 1)
        }
        accelerating = acceleration >= CALM_MS2
        braking = acceleration <= -CALM_MS2
    }

    /** Bilan du trajet qui se termine ; le suivant repart de zéro. */
    @Synchronized
    fun take(): EcoSummary = summary.also { summary = EcoSummary() }

    companion object {
        /** Environ 0,3 g : seuil courant des boîtes noires d'assurance. */
        const val HARD_ACCELERATION_MS2 = 3.0
        const val HARD_BRAKING_MS2 = 3.5
        const val CALM_MS2 = 1.5
        const val HIGH_RPM = 4_000
        const val CALM_RPM = 3_500
        private const val GLITCH_MS2 = 9.0
        private const val MIN_GAP_MS = 500L
        private const val MAX_GAP_MS = 3_000L
        private const val KMH_PER_MS = 3.6
        private const val MILLIS_PER_SECOND = 1_000.0
    }
}
