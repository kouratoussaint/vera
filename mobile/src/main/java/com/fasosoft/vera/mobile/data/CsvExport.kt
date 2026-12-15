package com.fasosoft.vera.mobile.data

import com.fasosoft.vera.core.sync.FillData
import com.fasosoft.vera.core.sync.TripData
import java.time.LocalDate

/** Ce qu'on exporte : les trajets ou les pleins. */
internal enum class ExportKind(val file: String) { TRIPS("trajets"), FILLS("pleins") }

/**
 * Dev Vera Mobile, Vera Mobile 0.18 (planche MobileBilanExport) : trajets ou pleins en CSV, pour un
 * tableur à la française (séparateur « ; », virgule décimale), du plus ancien au plus récent. Jamais
 * de positions. [month] : premier jour du mois, ou null pour tout le carnet.
 */
internal object CsvExport {
    private const val SEP = ";"
    private val TRIPS = listOf("date", "départ", "durée (min)", "km", "note", "litres", "F CFA")
    private val FILLS = listOf("date", "km au compteur", "litres", "F CFA", "plein complet", "L/100")

    /** « vera-trajets-2026-12.csv », « vera-pleins-tout.csv ». */
    fun name(kind: ExportKind, month: LocalDate?): String =
        "vera-${kind.file}-${month?.toString()?.take(MONTH_CHARS) ?: "tout"}.csv"

    fun trips(trips: List<TripData>, month: LocalDate?): List<String> =
        listOf(TRIPS.joinToString(SEP)) + trips.filter { inMonth(it.date, month) }
            .sortedWith(compareBy<TripData> { it.date }.thenBy { it.start })
            .map { trip ->
                listOf(
                    trip.date,
                    trip.start,
                    trip.minutes.toString(),
                    Words.decimal(trip.km),
                    trip.score?.toString().orEmpty(),
                    trip.liters?.let { Words.decimal(it, 2) }.orEmpty(),
                    trip.amount?.toString().orEmpty(),
                ).joinToString(SEP)
            }

    fun fills(fills: List<FillData>, month: LocalDate?): List<String> =
        listOf(FILLS.joinToString(SEP)) + FuelStats.lines(fills).filter { inMonth(it.fill.date, month) }
            .sortedWith(compareBy<FillLine> { it.fill.date }.thenBy { it.fill.km })
            .map { line ->
                listOf(
                    line.fill.date,
                    line.fill.km.toString(),
                    Words.decimal(line.fill.liters, 2),
                    line.fill.amount?.toString().orEmpty(),
                    if (line.fill.full) "oui" else "non",
                    line.per100?.let { Words.decimal(it) }.orEmpty(),
                ).joinToString(SEP)
            }

    private fun inMonth(date: String, month: LocalDate?): Boolean =
        month == null || Words.date(date)?.withDayOfMonth(1) == month

    private const val MONTH_CHARS = 7
}
