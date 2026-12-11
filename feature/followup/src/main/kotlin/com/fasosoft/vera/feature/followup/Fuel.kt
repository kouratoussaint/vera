package com.fasosoft.vera.feature.followup

import java.time.LocalDate

/** Un passage à la pompe. [amount] en francs CFA, s'il est connu ; [full] : réservoir rempli à ras. */
data class FuelFill(
    val id: Long = 0,
    val date: LocalDate,
    val km: Int,
    val liters: Double,
    val amount: Int? = null,
    val full: Boolean = true,
)

/**
 * Trajet entre deux pleins complets : le carburant mis au second plein (et aux pleins partiels
 * entre les deux) correspond à la distance parcourue.
 */
data class FuelSegment(val fromKm: Int, val toKm: Int, val liters: Double, val amount: Int?, val endFillId: Long) {
    val distanceKm: Int get() = toKm - fromKm

    /** Litres aux 100 km. */
    val consumption: Double get() = liters / distanceKm * HUNDRED_KM
}

/** Bilan du carburant ; les moyennes manquent tant qu'il n'y a pas deux pleins complets. */
data class FuelSummary(
    val average: Double?,
    val last: Double?,
    val costPer100Km: Double?,
    val monthLiters: Double,
    val monthAmount: Int?,
    val lastFill: FuelFill?,
    /** v0.44 : prix moyen du litre, sur les pleins dont le montant est connu. */
    val averagePrice: Double? = null,
)

/** Calcul de la consommation par la méthode « plein à plein ». Sans Android, entièrement testable. */
object FuelStats {
    /** Trajets entre pleins complets successifs, dans l'ordre du kilométrage. */
    fun segments(fills: List<FuelFill>): List<FuelSegment> {
        val ordered = fills.sortedWith(compareBy({ it.km }, { it.date }, { it.id }))
        val segments = mutableListOf<FuelSegment>()
        var start: FuelFill? = null
        var pending = mutableListOf<FuelFill>()
        for (fill in ordered) {
            val from = start
            if (from != null) pending.add(fill)
            if (!fill.full) continue
            if (from != null && fill.km > from.km) {
                val amounts = pending.map { it.amount }
                val amount = if (amounts.all { it != null }) amounts.sumOf { it ?: 0 } else null
                segments.add(FuelSegment(from.km, fill.km, pending.sumOf { it.liters }, amount, fill.id))
            }
            start = fill
            pending = mutableListOf()
        }
        return segments
    }

    fun summary(fills: List<FuelFill>, today: LocalDate): FuelSummary {
        val segments = segments(fills)
        val distance = segments.sumOf { it.distanceKm }
        val priced = segments.filter { it.amount != null }
        val pricedDistance = priced.sumOf { it.distanceKm }
        val month = fills.filter { it.date.year == today.year && it.date.month == today.month }
        val monthAmounts = month.mapNotNull { it.amount }
        return FuelSummary(
            average = segments.takeIf { distance > 0 }?.let { it.sumOf { s -> s.liters } / distance * HUNDRED_KM },
            last = segments.lastOrNull()?.consumption,
            costPer100Km = priced.takeIf { pricedDistance > 0 }
                ?.let { it.sumOf { s -> s.amount ?: 0 }.toDouble() / pricedDistance * HUNDRED_KM },
            monthLiters = month.sumOf { it.liters },
            monthAmount = monthAmounts.takeIf { it.isNotEmpty() }?.sum(),
            lastFill = fills.maxWithOrNull(compareBy({ it.date }, { it.km }, { it.id })),
            averagePrice = fills.filter { it.amount != null }.takeIf { p -> p.sumOf { it.liters } > 0 }
                ?.let { p -> p.sumOf { it.amount ?: 0 } / p.sumOf { it.liters } },
        )
    }

    /** v0.44 : courbe de l'écran Carburant, une consommation par plein complet, dans l'ordre. */
    fun curve(fills: List<FuelFill>): List<Double> = segments(fills).map { it.consumption }
}

private const val HUNDRED_KM = 100.0
