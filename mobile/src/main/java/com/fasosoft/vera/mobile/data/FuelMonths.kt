package com.fasosoft.vera.mobile.data

import java.time.LocalDate

/**
 * Les pleins d'un mois (Dev Vera Mobile 0.14) : clé « m:2026-12-01 », premier jour, pleins du plus
 * récent au plus ancien.
 */
internal data class FuelMonth(val key: String, val start: LocalDate?, val lines: List<FillLine>) {
    val liters: Double get() = lines.sumOf { it.fill.liters }
    val amount: Int get() = lines.sumOf { it.fill.amount ?: 0 }
    val per100: Double? get() = lines.mapNotNull { it.per100 }.takeIf { it.isNotEmpty() }?.average()
}

/**
 * Dev Vera Mobile, Vera Mobile 0.14 (planche MobileTrajetsReplis) : tous les pleins rangés par
 * mois, du plus récent au plus ancien, avec litres, dépense et consommation du mois.
 */
internal object FuelMonths {
    fun of(lines: List<FillLine>): List<FuelMonth> = lines
        .groupBy { line -> Words.date(line.fill.date)?.withDayOfMonth(1) }
        .entries
        .sortedWith(compareByDescending(nullsFirst()) { it.key })
        .map { (first, list) ->
            FuelMonth(
                "m:${first ?: "?"}",
                first,
                list.sortedWith(compareByDescending<FillLine> { it.fill.date }.thenByDescending { it.fill.km }),
            )
        }

    /** « 2 pleins · 75 L · 7,1 L/100 ». */
    fun summary(month: FuelMonth): String {
        val count = month.lines.size
        val liters = month.liters
        val shown = if (liters % 1.0 == 0.0) liters.toInt().toString() else Words.decimal(liters)
        val parts = mutableListOf(if (count == 1) "1 plein" else "$count pleins", "$shown L")
        month.per100?.let { parts += "${Words.decimal(it)} L/100" }
        return parts.joinToString(" · ")
    }
}
