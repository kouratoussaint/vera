package com.fasosoft.vera.core.support

/** Ce que Vera a vu d'un code du boîtier CAN : ses pas de +1 et ses retours à zéro (v0.52). */
data class CanCounterStats(val steps: Int = 0, val wraps: Int = 0) {
    /** Un compteur monte de 1 en 1 et repart de zéro sans cesse, sans que personne ne touche à rien. */
    val isCounter: Boolean get() = wraps >= CanCounters.WRAPS && steps >= wraps * CanCounters.STEPS_PER_WRAP
}

/**
 * Compteurs du boîtier CAN (v0.52). Le relevé du 11 déc. 2026 montre deux codes (105 et 134) qui
 * comptent en boucle toutes les 5 secondes : ils remplissaient la liste des changements et
 * cachaient les molettes. Un code qui a fait trois tours (montée de 1 en 1, puis retour à zéro)
 * est tenu pour un compteur : ses changements ne sont plus notés, sa valeur reste affichée.
 * Une molette ne fait pas ça : elle monte et descend, sans repartir de zéro à chaque tour.
 */
object CanCounters {
    const val WRAPS = 3
    const val STEPS_PER_WRAP = 3
    private const val MIN_TOP = 3

    fun next(stats: CanCounterStats, change: CanChange): CanCounterStats {
        val before = change.before
        val after = change.after
        return when {
            before == null || after == null -> stats
            after == before + 1 -> stats.copy(steps = stats.steps + 1)
            after == 0 && before >= MIN_TOP -> stats.copy(wraps = stats.wraps + 1)
            else -> stats
        }
    }
}
