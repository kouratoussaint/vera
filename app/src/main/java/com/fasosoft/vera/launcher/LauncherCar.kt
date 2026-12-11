package com.fasosoft.vera.launcher

import android.view.View
import android.widget.TextView
import com.fasosoft.vera.R
import com.fasosoft.vera.ui.Formats
import com.fasosoft.vera.ui.home.CarBoard
import com.fasosoft.vera.ui.home.CarItem
import com.fasosoft.vera.ui.home.HomeUi
import com.fasosoft.vera.ui.home.HomeViews
import com.fasosoft.vera.ui.home.carBanner
import com.fasosoft.vera.ui.home.carColor
import com.fasosoft.vera.ui.home.carKey
import com.fasosoft.vera.ui.home.carValue
import com.fasosoft.vera.ui.stateColor

/* v0.49 : bloc Voiture vivant et bandeau voiture du lanceur, dans les trois thèmes. */

private val CAR_ROWS = listOf(R.id.launcherCar1, R.id.launcherCar2, R.id.launcherCar3)

/** Trois lignes au plus, choisies par [CarBoard] ; une ligne sans information est cachée. */
internal fun HomeViews.carLines(home: HomeUi, visible: Boolean) {
    val items = if (visible) CarBoard.items(home, CAR_ROWS.size) else emptyList()
    CAR_ROWS.forEachIndexed { index, id ->
        val row = root.findViewById<View>(id) ?: return@forEachIndexed
        val item = items.getOrNull(index)
        row.visibility = if (item == null) View.GONE else View.VISIBLE
        if (item != null) {
            row.findViewById<TextView>(R.id.launcherCarKey).text = context.carKey(item)
            row.findViewById<TextView>(R.id.launcherCarValue).apply {
                text = context.carValue(item)
                stateColor(carColor(item))
            }
        }
    }
}

/** Bandeau : alerte moteur ou échéance à 7 jours ou moins ; son étiquette dit quel écran ouvrir. */
internal fun HomeViews.carAlert(home: HomeUi) {
    val banner = root.findViewById<TextView>(R.id.launcherCarAlert) ?: return
    val item = CarBoard.banner(home)
    banner.visibility = if (item == null) View.GONE else View.VISIBLE
    banner.tag = item
    // v0.50 : en Lagon, le bandeau prend la place du logo dans l'en-tête
    show(R.id.launcherBrand, item == null)
    if (item != null) banner.text = context.carBanner(item)
}

/**
 * v0.49 : trajet en cours dans chaque thème — une ligne (Aurore, Harmattan) ou une ligne de la
 * colonne de Carbone (« TRAJET · 24 MIN », « 18,4 km »).
 */
internal fun HomeViews.tripLine(home: HomeUi) {
    val trip = home.trip
    root.findViewById<TextView>(R.id.launcherTrip)?.text = trip?.let {
        val details = context.carValue(CarItem.Trip(it.minutes, it.km))
        val withL100 = it.liters?.takeIf { _ -> it.km >= 1.0 }?.let { liters ->
            context.getString(R.string.car_value_trip_l100, details, Formats.decimal(liters / it.km * HUNDRED_KM))
        } ?: details
        context.getString(R.string.car_trip_line, withL100)
    } ?: context.getString(R.string.car_trip_none)
    val row = root.findViewById<View>(R.id.launcherTripRow) ?: return
    row.findViewById<TextView>(R.id.launcherCarKey).text =
        trip?.let { context.getString(R.string.car_trip_key_minutes, it.minutes) }
            ?: context.getString(R.string.car_key_trip_short)
    row.findViewById<TextView>(R.id.launcherCarValue).apply {
        text = trip?.let { Formats.decimal(it.km) + " km" } ?: context.getString(R.string.car_trip_none_short)
        stateColor(if (trip == null) R.attr.veraTextSecondary else R.attr.veraText)
    }
}

private const val HUNDRED_KM = 100.0
