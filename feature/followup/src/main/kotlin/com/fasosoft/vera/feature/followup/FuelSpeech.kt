package com.fasosoft.vera.feature.followup

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Ce que Vera dit du carburant : consommation, dernier plein, dépenses du mois (F10). */
class FuelSpeech(private val phrases: FollowUpPhrases) {
    fun consumption(fills: List<FuelFill>, today: LocalDate): String {
        val summary = FuelStats.summary(fills, today)
        val average = summary.average ?: return phrases.consommationInconnue
        val sentence = phrases.consommation.replace("{moyenne}", decimal(average))
        val last = summary.last?.takeIf { FuelStats.segments(fills).size > 1 }
            ?.let { phrases.consommationDernier.replace("{dernier}", decimal(it)) }
        return listOfNotNull(sentence, last).joinToString(" ")
    }

    fun lastFill(fills: List<FuelFill>, today: LocalDate): String {
        val fill = FuelStats.summary(fills, today).lastFill ?: return phrases.aucunPlein
        val days = ChronoUnit.DAYS.between(fill.date, today)
        val whenText = when (days) {
            0L -> phrases.aujourdhui
            1L -> phrases.hier
            else -> phrases.ilYa.replace("{jours}", phrases.dayCount(days))
        }
        val template = if (fill.amount != null) phrases.dernierPleinMontant else phrases.dernierPlein
        return template.replace("{quand}", whenText)
            .replace("{litres}", decimal(fill.liters))
            .replace("{montant}", fill.amount.toString())
    }

    fun monthSpending(fills: List<FuelFill>, today: LocalDate): String {
        val summary = FuelStats.summary(fills, today)
        return when {
            summary.monthLiters <= 0.0 -> phrases.aucunPleinMois
            summary.monthAmount == null -> phrases.litresMois.replace("{litres}", decimal(summary.monthLiters))
            else -> phrases.depensesMois.replace("{litres}", decimal(summary.monthLiters))
                .replace("{montant}", summary.monthAmount.toString())
        }
    }

    companion object {
        fun french() = FuelSpeech(FollowUpPhrases.loadFrench())

        /** « 7,8 », « 32 » : une décimale au plus, virgule française, lue correctement par la synthèse. */
        fun decimal(value: Double): String = String.format(Locale.FRENCH, "%.1f", value).removeSuffix(",0")
    }
}
