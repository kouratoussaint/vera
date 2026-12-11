package com.fasosoft.vera.launcher

import android.content.Intent
import android.view.View
import android.widget.TextView
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.assistant.trip.TripReport
import com.fasosoft.vera.service.TripState
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.trips.TripReportActivity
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
 * colonne de Carbone (« TRAJET · 24 MIN », « 18,4 km »). v0.55 : à l'arrêt, le dernier trajet et sa
 * note pendant 30 minutes ; un appui ouvre son bilan.
 */
internal fun HomeViews.tripLine(home: HomeUi) {
    val trip = home.trip
    val last = VeraState.lastTrip.value?.takeIf { trip == null && it.recent(home.now) }
    val line = root.findViewById<TextView>(R.id.launcherTrip)
    line?.text = when {
        trip != null -> context.getString(R.string.car_trip_line, tripDetails(trip))
        last != null -> context.getString(R.string.car_trip_last, lastDetails(last), last.score)
        else -> context.getString(R.string.car_trip_none)
    }
    val row = root.findViewById<View>(R.id.launcherTripRow)
    listOfNotNull(line, row).forEach { it.opensReport(last != null) }
    row?.let { tripRow(it, trip, last) }
}

/** Ligne de trajet de Carbone, Lagon et Course : clé et kilomètres. */
private fun HomeViews.tripRow(row: View, trip: TripState?, last: TripReport?) {
    row.findViewById<TextView>(R.id.launcherCarKey).text = when {
        trip != null -> context.getString(R.string.car_trip_key_minutes, trip.minutes)
        last != null -> context.getString(R.string.car_trip_key_last, last.score)
        else -> context.getString(R.string.car_key_trip_short)
    }
    row.findViewById<TextView>(R.id.launcherCarValue).apply {
        text =
            (trip?.km ?: last?.km)?.let { Formats.decimal(it) + " km" }
                ?: context.getString(R.string.car_trip_none_short)
        stateColor(if (trip == null && last == null) R.attr.veraTextSecondary else R.attr.veraText)
    }
}

private fun HomeViews.tripDetails(trip: TripState): String {
    val details = context.carValue(CarItem.Trip(trip.minutes, trip.km))
    return trip.liters?.takeIf { trip.km >= 1.0 }?.let { liters ->
        context.getString(R.string.car_value_trip_l100, details, Formats.decimal(liters / trip.km * HUNDRED_KM))
    } ?: details
}

private fun HomeViews.lastDetails(report: TripReport): String =
    context.carValue(CarItem.Trip(report.minutes, report.km))

/** v0.55 : un appui ouvre le bilan du dernier trajet, tant qu'il est affiché. */
private fun View.opensReport(enabled: Boolean) {
    if (enabled) {
        setOnClickListener { context.startActivity(Intent(context, TripReportActivity::class.java)) }
    } else {
        setOnClickListener(null)
    }
    isClickable = enabled
}

private const val HUNDRED_KM = 100.0
