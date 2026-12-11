package com.fasosoft.vera.ui

import android.content.Context
import com.fasosoft.vera.R
import com.fasosoft.vera.ui.home.CarBoard
import com.fasosoft.vera.ui.home.CarItem
import com.fasosoft.vera.ui.home.HomeUi
import com.fasosoft.vera.ui.home.carKey
import com.fasosoft.vera.ui.home.carValue

/*
 * v0.49 : valeurs du moment dans les tuiles du hub Voiture, au lieu d'un texte fixe.
 * Sans donnée, la tuile garde son texte habituel (« Pleins et consommation »…).
 */

/** Échéance à 30 jours ou moins, sinon prochain entretien : « Vidange dans 1 240 km ». */
internal fun Context.followUpText(home: HomeUi): String = CarBoard.items(home, ALL)
    .firstOrNull { it is CarItem.Deadline || it is CarItem.Service }
    ?.let { "${carKey(it)} ${carValue(it)}" }
    ?: getString(R.string.car_follow_up)

/** « 62 % · 410 km », ou la consommation moyenne sans niveau lu. */
internal fun Context.fuelText(home: HomeUi): String = CarBoard.items(home, ALL)
    .firstOrNull { it is CarItem.Fuel }
    ?.let { carValue(it) }
    ?: getString(R.string.car_fuel)

/** « Aucun code défaut · 89 °C », « P0171 · touche pour lire », ou boîtier non relié. */
internal fun Context.engineText(home: HomeUi): String {
    val readings = home.readings ?: return getString(R.string.car_engine_off)
    val codes = home.obd.snapshot.codes.orEmpty()
    val alert = CarBoard.items(home, ALL).firstOrNull { it is CarItem.EngineAlert }
    return when {
        codes.isNotEmpty() && alert != null -> getString(R.string.car_engine_codes, carValue(alert))
        readings.coolantC != null -> getString(
            R.string.car_engine_ok,
            getString(R.string.car_value_temp, readings.coolantC),
        )
        else -> getString(R.string.car_engine)
    }
}

private const val ALL = 6
