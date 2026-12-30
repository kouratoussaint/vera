package com.fasosoft.vera.feature.obd

/**
 * Consommation aux 100 km affichée en roulant (v1.1.0). Rapport du porteur du 30 déc. : 210 ou
 * 1 023 L/100 affichés pendant le trajet, alors que le bilan à l'arrivée est juste.
 *
 * Avant, chaque relevé divisait le débit du moment par la vitesse du moment : en démarrant à
 * 5 km/h, 10 L/h donnaient 200 L/100. Maintenant, litres et kilomètres sont additionnés relevé
 * par relevé sur les [windowMs] dernières millisecondes, comme pour le bilan du trajet. Sous
 * [MIN_KMH] de moyenne, ou sur moins de [MIN_SPAN_MS] de relevés, il n'y a pas de valeur aux 100 km :
 * l'écran montre alors les litres par heure.
 */
class ConsumptionWindow(private val windowMs: Long = WINDOW_MS) {
    private class Slice(val atMs: Long, val hours: Double, val liters: Double, val km: Double)

    private val slices = ArrayDeque<Slice>()
    private var lastAt: Long? = null

    /** Pointe du calcul d'avant déjà notée au journal pour cette liaison (une ligne par liaison). */
    var peakNoted = false

    /** Relevé suivant ; renvoie la consommation aux 100 km des dernières secondes, ou `null`. */
    @Synchronized
    fun add(rateLh: Double?, speedKmh: Int?, nowMs: Long): Double? {
        val previous = lastAt
        lastAt = nowMs
        if (rateLh == null || speedKmh == null) {
            slices.clear()
        } else if (previous != null && nowMs > previous) {
            val hours = (nowMs - previous).coerceAtMost(MAX_GAP_MS) / MILLIS_PER_HOUR
            slices.addLast(Slice(nowMs, hours, rateLh * hours, speedKmh * hours))
        }
        while (slices.isNotEmpty() && slices.first().atMs <= nowMs - windowMs) slices.removeFirst()
        return current()
    }

    private fun current(): Double? {
        val hours = slices.sumOf { it.hours }
        val km = slices.sumOf { it.km }
        val enough = hours * MILLIS_PER_HOUR >= MIN_SPAN_MS && km / hours >= MIN_KMH
        return (slices.sumOf { it.liters } / km * HUNDRED).takeIf { enough && it <= MAX_L100 }
    }

    /** Liaison perdue : les relevés d'avant ne comptent plus. */
    @Synchronized
    fun reset() {
        slices.clear()
        lastAt = null
        peakNoted = false
    }

    companion object {
        const val WINDOW_MS = 30_000L
        const val MIN_SPAN_MS = 9_000L
        const val MIN_KMH = 20.0
        const val MAX_L100 = 99.9
        private const val MAX_GAP_MS = 15_000L
        private const val MILLIS_PER_HOUR = 3_600_000.0
        private const val HUNDRED = 100.0
    }
}
