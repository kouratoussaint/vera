package com.fasosoft.vera.feature.speed

/**
 * Écran de veille horloge (F31) : à l'arrêt, après [IDLE_MS] sans toucher l'écran, l'accueil
 * laisse place à une grande horloge sur fond noir. Pour ne pas marquer l'écran, l'horloge change
 * de place chaque minute. Temps en millisecondes d'une horloge monotone.
 */
object ScreenSaver {
    const val IDLE_MS = 2 * 60_000L

    /** Au-delà, la voiture roule : c'est le mode conduite qui s'affiche. */
    const val STOPPED_KMH = 5

    fun shouldShow(
        enabled: Boolean,
        nowMillis: Long,
        lastTouchMillis: Long,
        speedKmh: Int?,
        driving: Boolean,
    ): Boolean = enabled && !driving && (speedKmh ?: 0) < STOPPED_KMH && nowMillis - lastTouchMillis >= IDLE_MS

    /**
     * Décalage de l'horloge pour la minute [minute] : une position pseudo-aléatoire mais
     * reproductible dans la marge libre [freeX] × [freeY], jamais deux fois de suite la même.
     */
    fun offset(minute: Long, freeX: Int, freeY: Int): Pair<Int, Int> {
        if (freeX <= 0 && freeY <= 0) return 0 to 0
        val mixed = mix(minute)
        val x = if (freeX > 0) Math.floorMod(mixed, freeX.toLong() + 1).toInt() else 0
        val y = if (freeY > 0) Math.floorMod(mixed ushr HALF, freeY.toLong() + 1).toInt() else 0
        return x to y
    }

    /** Brassage d'entier (SplitMix64) : des minutes voisines donnent des positions éloignées. */
    private fun mix(value: Long): Long {
        var z = value + GOLDEN
        z = (z xor (z ushr SHIFT_1)) * MUL_1
        z = (z xor (z ushr SHIFT_2)) * MUL_2
        return z xor (z ushr SHIFT_3)
    }

    private const val HALF = 32
    private const val GOLDEN = -0x61c8864680b583ebL
    private const val MUL_1 = -0x40a7b892e31b1a47L
    private const val MUL_2 = -0x6b2fb644ecceee15L
    private const val SHIFT_1 = 30
    private const val SHIFT_2 = 27
    private const val SHIFT_3 = 31
}
