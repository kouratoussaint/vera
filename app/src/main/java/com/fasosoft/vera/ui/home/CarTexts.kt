package com.fasosoft.vera.ui.home

import android.content.Context
import androidx.annotation.AttrRes
import com.fasosoft.vera.R
import com.fasosoft.vera.ui.Formats

/* v0.49 : mots du bloc Voiture, du bandeau voiture et des tuiles du hub Voiture. */

/** « dans 1 240 km », « en retard de 3 jours », « aujourd'hui ». */
fun Context.remainingText(km: Int?, days: Long?): String = when {
    km != null && km > 0 -> getString(R.string.home_in_km, Formats.km(km))
    km != null -> getString(R.string.home_late_km, Formats.km(-km))
    days != null && days > 0 -> resources.getQuantityString(R.plurals.home_in_days, days.toInt(), days.toInt())
    days != null && days < 0 -> resources.getQuantityString(R.plurals.home_late_days, (-days).toInt(), (-days).toInt())
    else -> getString(R.string.home_today)
}

/** Libellé d'une ligne : « Carburant », « Vidange », « Assurance »… */
fun Context.carKey(item: CarItem): String = when (item) {
    is CarItem.EngineAlert -> getString(
        when {
            item.codes.isNotEmpty() -> R.string.car_key_code
            item.hotC != null -> R.string.car_key_overheat
            else -> R.string.car_key_battery
        },
    )
    is CarItem.Deadline -> item.name
    is CarItem.Fuel -> getString(R.string.car_key_fuel)
    is CarItem.Trip -> getString(R.string.car_key_trip)
    is CarItem.Service -> item.name
    is CarItem.EngineOk -> getString(R.string.car_key_engine)
}

/** Valeur d'une ligne : « 62 % · 410 km », « dans 1 240 km », « P0171 »… */
fun Context.carValue(item: CarItem): String = when (item) {
    is CarItem.EngineAlert -> engineAlertValue(item)
    is CarItem.Deadline -> remainingText(null, item.days)
    is CarItem.Fuel -> fuelValue(item)
    is CarItem.Trip -> getString(R.string.car_value_trip, item.minutes, Formats.decimal(item.km))
    is CarItem.Service -> remainingText(item.remainingKm, item.remainingDays)
    is CarItem.EngineOk -> listOfNotNull(
        item.coolantC?.let { getString(R.string.car_value_temp, it) },
        item.volts?.let { getString(R.string.car_value_volts, Formats.decimal(it)) },
    ).joinToString(SEPARATOR)
}

/** Phrase du bandeau voiture. */
fun Context.carBanner(item: CarItem): String = when (item) {
    is CarItem.EngineAlert -> when {
        item.codes.isNotEmpty() -> getString(R.string.car_banner_code, engineAlertValue(item))
        item.hotC != null -> getString(R.string.car_banner_hot, item.hotC)
        else -> getString(R.string.car_banner_battery, engineAlertValue(item))
    }
    is CarItem.Deadline -> getString(R.string.car_banner_deadline, item.name, remainingText(null, item.days))
    else -> carValue(item)
}

/** Couleur de la valeur : rouge, orange, vert pour un moteur sans souci, sinon le texte. */
@AttrRes
fun carColor(item: CarItem): Int = when {
    item.level == CarLevel.ALERT -> R.attr.veraDanger
    item.level == CarLevel.WATCH -> R.attr.veraWarning
    item is CarItem.EngineOk -> R.attr.veraPositive
    else -> R.attr.veraText
}

private fun Context.fuelValue(item: CarItem.Fuel): String {
    val live = listOfNotNull(
        item.percent?.let { getString(R.string.car_value_percent, it) },
        item.rangeKm?.let(Formats::km),
    )
    val average = item.averageL100?.let { getString(R.string.car_value_l100, Formats.decimal(it)) }
    return live.ifEmpty { listOfNotNull(average) }.joinToString(SEPARATOR)
}

private fun Context.engineAlertValue(item: CarItem.EngineAlert): String = when {
    item.codes.size == 1 -> item.codes.first()
    item.codes.isNotEmpty() -> resources.getQuantityString(R.plurals.car_value_codes, item.codes.size, item.codes.size)
    item.hotC != null -> getString(R.string.car_value_temp, item.hotC)
    else -> getString(R.string.car_value_volts, Formats.decimal(item.lowVolts ?: 0.0))
}

private const val SEPARATOR = " · "
