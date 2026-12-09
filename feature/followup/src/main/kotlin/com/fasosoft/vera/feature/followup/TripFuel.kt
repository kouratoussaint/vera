package com.fasosoft.vera.feature.followup

import java.time.LocalDate
import kotlin.math.roundToInt

/** Carburant d'un trajet (F26) : litres, et coût en F CFA si le prix au litre est connu. */
data class TripFuel(val liters: Double, val amount: Int?) {
    companion object {
        /**
         * [obdLiters] : litres mesurés par l'OBD pendant le trajet, s'il y en a. Sinon, estimation par
         * la consommation moyenne des pleins. Le prix vient du dernier plein dont le montant est connu.
         */
        fun estimate(km: Int, obdLiters: Double?, fills: List<FuelFill>, today: LocalDate): TripFuel? {
            val average = FuelStats.summary(fills, today).average
            val liters = obdLiters?.takeIf { it > 0 } ?: average?.let { it * km / HUNDRED_KM } ?: return null
            val price = fills.filter { it.amount != null && it.liters > 0 }
                .maxWithOrNull(compareBy({ it.date }, { it.km }))
                ?.let { checkNotNull(it.amount) / it.liters }
            val amount = price?.let { (liters * it / ROUNDING).roundToInt() * ROUNDING.toInt() }
            return TripFuel(liters, amount)
        }

        private const val HUNDRED_KM = 100.0
        private const val ROUNDING = 25.0
    }
}
