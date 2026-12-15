package com.fasosoft.vera.mobile.data

import com.fasosoft.vera.core.sync.FillData
import java.time.LocalDate
import kotlin.math.roundToInt

/** Consommation du mois [month] ([now] L/100) plus forte que l'habitude ([usual]) de [percent] %. */
internal data class FuelAlert(val month: LocalDate, val now: Double, val usual: Double, val percent: Int)

/**
 * Dev Vera Mobile, Vera Mobile 0.19 (planche MobileRechercheHistorique) : alerte de consommation.
 * Dès deux pleins mesurés dans le mois, si leur moyenne dépasse de 15 % celle des pleins mesurés
 * des trois mois d'avant (deux au moins), l'alerte vaut pour le mois. Rien sinon.
 */
internal object FuelAlerts {
    private const val MIN_FILLS = 2
    private const val MONTHS_BEFORE = 3L
    private const val LIMIT = 1.15
    private const val PERCENT = 100

    fun of(fills: List<FillData>, today: LocalDate): FuelAlert? {
        val month = today.withDayOfMonth(1)
        val lines = FuelStats.lines(fills).mapNotNull { line ->
            line.per100?.let { Words.date(line.fill.date)?.withDayOfMonth(1)?.to(it) }
        }
        val now = lines.filter { it.first == month }.map { it.second }
        val before = lines.filter { it.first < month && it.first >= month.minusMonths(MONTHS_BEFORE) }.map { it.second }
        if (now.size < MIN_FILLS || before.size < MIN_FILLS) return null
        val alert =
            FuelAlert(
                month,
                now.average(),
                before.average(),
                ((now.average() / before.average() - 1) * PERCENT).roundToInt(),
            )
        return alert.takeIf { alert.now >= alert.usual * LIMIT }
    }

    /** Clé des rappels déjà montrés : une seule notification par mois. */
    fun key(alert: FuelAlert): String = "conso:${alert.month}"
}
