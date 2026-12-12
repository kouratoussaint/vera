package com.fasosoft.vera.mobile.data

import com.fasosoft.vera.core.sync.FillData
import java.time.LocalDate

/** Un plein et la consommation qu'il mesure (plein à plein), s'il la mesure. */
internal data class FillLine(val fill: FillData, val per100: Double?)

/** Chiffres de l'écran Carburant (maquette MobileCarburant). */
internal data class FuelSummary(
    val average: Double?,
    val monthSpend: Int,
    val pricePerLiter: Int?,
    val curve: List<Double>,
    val lines: List<FillLine>,
)

/**
 * Consommation à la méthode du plein à plein : à chaque plein complet, les litres mis depuis le
 * plein complet précédent (celui-ci exclu) divisés par les kilomètres parcourus entre les deux.
 */
internal object FuelStats {
    private const val HUNDRED = 100.0
    const val CURVE_FILLS = 12

    /** [fills] dans n'importe quel ordre ; lignes rendues du plus récent au plus ancien. */
    fun summary(fills: List<FillData>, today: LocalDate): FuelSummary {
        val lines = lines(fills)
        val measured = lines.filter { it.per100 != null }
        val month = fills.filter {
            Words.date(it.date)?.let { d -> d.year == today.year && d.month == today.month } ==
                true
        }
        val priced = fills.filter { it.amount != null && it.liters > 0 }
        val liters = priced.sumOf { it.liters }
        return FuelSummary(
            average = average(fills),
            monthSpend = month.sumOf { it.amount ?: 0 },
            pricePerLiter = if (liters > 0) (priced.sumOf { it.amount ?: 0 } / liters).toInt() else null,
            curve = measured.take(CURVE_FILLS).mapNotNull { it.per100 }.reversed(),
            lines = lines,
        )
    }

    fun lines(fills: List<FillData>): List<FillLine> {
        val ordered = fills.sortedWith(compareBy<FillData> { it.km }.thenBy { it.date })
        var previous: FillData? = null
        var liters = 0.0
        val lines = ordered.map { fill ->
            liters += fill.liters
            var per100: Double? = null
            if (fill.full) {
                val from = previous
                if (from != null && fill.km > from.km) per100 = liters / (fill.km - from.km) * HUNDRED
                previous = fill
                liters = 0.0
            }
            FillLine(fill, per100)
        }
        return lines.reversed()
    }

    /** Moyenne sur tous les intervalles mesurés : litres totaux sur kilomètres totaux. */
    fun average(fills: List<FillData>): Double? {
        val ordered = fills.sortedWith(compareBy<FillData> { it.km }.thenBy { it.date })
        val firstFull = ordered.indexOfFirst { it.full }
        val lastFull = ordered.indexOfLast { it.full }
        if (firstFull < 0 || lastFull <= firstFull) return null
        val km = ordered[lastFull].km - ordered[firstFull].km
        val liters = ordered.subList(firstFull + 1, lastFull + 1).sumOf { it.liters }
        return if (km > 0) liters / km * HUNDRED else null
    }
}
