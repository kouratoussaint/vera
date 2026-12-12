package com.fasosoft.vera.trips

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.data.followup.restoreTrip
import com.fasosoft.vera.data.followup.setTripPurpose
import com.fasosoft.vera.feature.followup.FuelSpeech
import com.fasosoft.vera.feature.followup.TripEntry
import com.fasosoft.vera.feature.followup.TripLog
import com.fasosoft.vera.feature.followup.TripPeriod
import com.fasosoft.vera.feature.followup.TripPlaces
import com.fasosoft.vera.feature.followup.TripPurpose
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.support.ShareKind
import com.fasosoft.vera.support.chooseAndShare
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.Motion
import com.fasosoft.vera.ui.UndoBar
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.expandTouch
import com.fasosoft.vera.ui.stateColor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Carnet de trajets (v0.19, v0.29) : bilan de la semaine (v0.60 : avec la note de conduite
 * moyenne) et du mois, kilomètres par jour du mois,
 * trajets regroupés par jour avec un tri au choix. Tous les trajets sont notés dès 100 m ; un
 * appui marque un trajet pro ou perso, un appui long l'efface. v0.62 : « Lieux » ouvre les
 * positions du trajet quand le conducteur a choisi de les garder.
 */
class TripsActivity : VeraActivity() {
    private lateinit var list: LinearLayout
    private lateinit var preferences: VeraPreferences
    private var trips: List<TripEntry> = emptyList()
    private var placed: Set<Long> = emptySet()
    private val undo by lazy { UndoBar(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_trips)
        preferences = VeraPreferences(this)
        list = findViewById(R.id.tripList)
        findViewById<View>(R.id.back).apply {
            setOnClickListener { finish() }
            expandTouch()
        }
        findViewById<DockView>(R.id.dock).bind(this, DockView.Destination.CAR)
        // v0.44 : envoi par période
        findViewById<View>(R.id.tripsSend).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(R.string.trips_send)
                .setItems(R.array.trips_periods) { _, which ->
                    chooseAndShare(this, ShareKind.TRIPS, TripPeriod.entries[which])
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    VeraState.followUp.trips.collect {
                        trips = it
                        render()
                    }
                }
                // v0.62 : trajets qui ont des positions
                VeraState.followUp.placedTrips.collect {
                    placed = it
                    render()
                }
            }
        }
    }

    private fun render() {
        // v0.62 : ce qui est gardé des lieux, selon Réglages › Conduite
        findViewById<TextView>(R.id.tripsPrivacy).setText(
            when (preferences.tripPlaces) {
                TripPlaces.OFF -> R.string.trips_private
                TripPlaces.ENDS -> R.string.trips_private_ends
                TripPlaces.TRACK -> R.string.trips_private_track
            },
        )
        val today = LocalDate.now()
        val week = TripLog.week(trips, today)
        val month = TripLog.month(trips, today)
        figures(R.id.weekRow1, listOf(week.count.toString() to R.string.trips_count, km(week.km) to R.string.trips_km))
        // v0.60 : note de conduite moyenne de la semaine (trajets avec bilan)
        findViewById<TextView>(R.id.weekMore).text = listOfNotNull(
            getString(R.string.trips_week_more, duration(week.minutes), fuel(week.liters)),
            week.score?.let { getString(R.string.trips_score, FuelSpeech.decimal(it)) },
        ).joinToString(" · ")
        figures(
            R.id.monthRow,
            listOf(month.count.toString() to R.string.trips_count, km(month.km) to R.string.trips_km),
        )
        // v0.44 : bilan du mois, kilomètres pro et carburant payé
        findViewById<TextView>(R.id.monthPro).apply {
            text = listOfNotNull(
                getString(R.string.trips_month_pro, km(month.proKm)).takeIf { month.proKm > 0 },
                month.amount?.let { getString(R.string.trips_month_cost, it) },
            ).joinToString(" · ")
            visibility = if (text.isEmpty()) View.GONE else View.VISIBLE
        }
        findViewById<DailyBarsView>(R.id.tripChart).setValues(TripLog.daily(trips, today).map { it.second })
        sorts(findViewById(R.id.tripSorts), preferences.tripSort, preferences.tripMerge) { sort, merge ->
            preferences.tripSort = sort
            preferences.tripMerge = merge
            render()
        }
        list.removeAllViews()
        TripLog.days(trips, preferences.tripSort, preferences.tripMerge).take(MAX_DAYS).forEach { day ->
            list.addView(dayHeader(day))
            day.trips.forEach { list.addView(row(it)) }
        }
        findViewById<View>(R.id.tripEmpty).visibility = if (trips.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun figures(rowId: Int, values: List<Pair<String, Int>>) {
        val row = findViewById<LinearLayout>(rowId)
        row.removeAllViews()
        values.forEach { (value, label) ->
            val item = LayoutInflater.from(this).inflate(R.layout.item_figure, row, false)
            item.findViewById<TextView>(R.id.figureValue).text = value
            item.findViewById<TextView>(R.id.figureLabel).setText(label)
            item.contentDescription = "${getString(label)} : $value"
            row.addView(item)
        }
    }

    private fun dayHeader(day: com.fasosoft.vera.feature.followup.TripDay): View {
        val view = LayoutInflater.from(this).inflate(R.layout.item_trip_day, list, false)
        view.findViewById<TextView>(R.id.dayTitle).text =
            day.date.format(DAY).replaceFirstChar { it.uppercaseChar() }
        val count = resources.getQuantityString(R.plurals.trips_count_value, day.totals.count, day.totals.count)
        val detail = getString(R.string.trips_day_detail, count, km(day.totals.km), duration(day.totals.minutes))
        view.findViewById<TextView>(R.id.dayDetail).text =
            listOfNotNull(detail, day.totals.amount?.let { getString(R.string.trips_amount, it) }).joinToString(" · ")
        return view
    }

    private fun row(trip: TripEntry): View {
        val view = LayoutInflater.from(this).inflate(R.layout.item_trip, list, false)
        val hours = getString(R.string.trips_span, trip.start.format(HOUR), trip.end.format(HOUR))
        view.findViewById<TextView>(R.id.tripWhen).text = hours
        view.findViewById<TextView>(R.id.tripDetail).text = listOfNotNull(
            duration(trip.minutes),
            trip.liters?.let { getString(R.string.trips_liters, FuelSpeech.decimal(it)) },
            trip.amount?.let { getString(R.string.trips_amount, it) },
            trip.score?.let { getString(R.string.trips_score_row, it) },
        ).joinToString(" · ")
        view.findViewById<TextView>(R.id.tripKm).text = getString(R.string.trips_km_value, FuelSpeech.decimal(trip.km))
        view.findViewById<TextView>(R.id.tripPurpose).apply {
            visibility = if (trip.purpose == null) View.GONE else View.VISIBLE
            setText(if (trip.purpose == TripPurpose.PRO) R.string.trips_pro else R.string.trips_perso)
            stateColor(if (trip.purpose == TripPurpose.PRO) R.attr.veraAccent else R.attr.veraTextSecondary)
        }
        view.findViewById<TextView>(R.id.tripPlaces).apply {
            visibility = if (trip.id in placed) View.VISIBLE else View.GONE
            contentDescription = getString(R.string.trip_places_cd, trip.date.format(DAY), hours)
            setOnClickListener {
                TripPlacesActivity.open(this@TripsActivity, trip.id, "${trip.date.format(DAY)}, $hours")
            }
        }
        view.setOnClickListener { VeraState.followUp.setTripPurpose(trip.id, trip.purpose.next()) }
        // v0.44 : effacé tout de suite, « Annuler » le remet pendant cinq secondes
        view.setOnLongClickListener {
            VeraState.followUp.deleteTrip(trip.id)
            undo.show(getString(R.string.trips_deleted, trip.date.format(DAY), hours)) {
                VeraState.followUp.restoreTrip(trip)
            }
            true
        }
        Motion.pressable(view)
        return view
    }

    private fun km(value: Double) = FuelSpeech.decimal(value)

    private fun fuel(liters: Double?) = liters?.let { getString(R.string.trips_liters, FuelSpeech.decimal(it)) } ?: "—"

    private fun duration(total: Int): String {
        val hours = total / MINUTES_PER_HOUR
        val rest = total % MINUTES_PER_HOUR
        return if (hours == 0) getString(R.string.trips_minutes, rest) else getString(R.string.trips_hours, hours, rest)
    }

    private companion object {
        const val MAX_DAYS = 90
        const val MINUTES_PER_HOUR = 60
        val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)
        val HOUR: DateTimeFormatter = DateTimeFormatter.ofPattern("HH'h'mm", Locale.FRENCH)
    }
}

/** Sans motif, puis pro, puis perso, puis de nouveau sans motif. */
private fun TripPurpose?.next(): TripPurpose? = when (this) {
    null -> TripPurpose.PRO
    TripPurpose.PRO -> TripPurpose.PERSO
    TripPurpose.PERSO -> null
}
