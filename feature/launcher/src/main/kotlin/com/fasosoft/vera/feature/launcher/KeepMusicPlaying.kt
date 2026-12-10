package com.fasosoft.vera.feature.launcher

/**
 * « Garder la musique au retour sur l'accueil » : certains lecteurs, ou l'autoradio lui-même,
 * mettent la musique en pause quand on quitte le lecteur pour l'accueil de Vera. Si la musique
 * jouait et s'arrête juste avant ([BEFORE_MS]) ou juste après ([AFTER_MS]) l'arrivée sur
 * l'accueil, sans que le conducteur ni Vera n'y soient pour rien, il faut la relancer.
 * Une seule relance par arrivée sur l'accueil, pour ne jamais se battre avec le lecteur.
 */
class KeepMusicPlaying {
    private var shownAt: Long? = null
    private var used = false

    /**
     * L'accueil apparaît à [now]. [pausedAt] : dernier arrêt de la musique (horloge depuis le
     * démarrage), [pausedByVera] : arrêt demandé depuis Vera ou pendant qu'elle parlait.
     * Vrai s'il faut relancer la musique tout de suite.
     */
    fun onHomeShown(now: Long, enabled: Boolean, playing: Boolean, pausedAt: Long?, pausedByVera: Boolean): Boolean {
        shownAt = now
        used = false
        val justPaused = pausedAt != null && now - pausedAt in 0..BEFORE_MS
        return take(enabled && !playing && justPaused && !pausedByVera)
    }

    /** La musique vient de s'arrêter à [now] alors que l'accueil est affiché. Vrai s'il faut la relancer. */
    fun onPaused(now: Long, enabled: Boolean, pausedByVera: Boolean): Boolean {
        val since = shownAt ?: return false
        return take(enabled && !pausedByVera && now - since in 0..AFTER_MS)
    }

    /** L'accueil n'est plus devant. */
    fun onHomeHidden() {
        shownAt = null
    }

    private fun take(due: Boolean): Boolean {
        if (!due || used) return false
        used = true
        return true
    }

    companion object {
        /** Arrêt survenu en quittant le lecteur, juste avant l'affichage de l'accueil. */
        const val BEFORE_MS = 2_500L

        /** Arrêt survenu juste après l'affichage de l'accueil. */
        const val AFTER_MS = 5_000L
    }
}
