package com.fasosoft.vera.feature.launcher

/**
 * « Revenir à l'accueil après 30 s d'arrêt sur une autre appli » : la voiture est à l'arrêt
 * (vitesse connue, sous [STOP_KMH]) depuis [DELAY_MS] et une autre appli est devant.
 * Une seule fois par arrêt : il faut rouler à nouveau pour que le retour se redéclenche.
 */
class ReturnHomeTimer {
    private var stoppedSince: Long? = null
    private var done = false

    /** Vrai quand il faut revenir à l'accueil maintenant. */
    fun update(now: Long, enabled: Boolean, otherAppInFront: Boolean, speedKmh: Int?): Boolean {
        val stopped = speedKmh != null && speedKmh < STOP_KMH
        if (!stopped) {
            stoppedSince = null
            done = false
        }
        val since = if (stopped) stoppedSince ?: now.also { stoppedSince = it } else now
        val due = stopped && enabled && otherAppInFront && !done && now - since >= DELAY_MS
        if (due) done = true
        return due
    }

    companion object {
        const val DELAY_MS = 30_000L
        const val STOP_KMH = 5
    }
}
