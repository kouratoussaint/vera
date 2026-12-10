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
import com.fasosoft.vera.feature.followup.FuelSpeech
import com.fasosoft.vera.feature.followup.TripEntry
import com.fasosoft.vera.feature.followup.TripLog
import com.fasosoft.vera.feature.followup.TripTotals
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.Motion
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.expandTouch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Carnet de trajets (v0.19) : bilan de la semaine et du mois, derniers trajets du véhicule actif.
 * Les trajets sont notés seuls à l'arrivée ; un appui long en efface un. Aucune position.
 */
class TripsActivity : VeraActivity() {
    private lateinit var list: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_trips)
        list = findViewById(R.id.tripList)
        findViewById<View>(R.id.back).apply {
            setOnClickListener { finish() }
            expandTouch()
        }
        findViewById<DockView>(R.id.dock).bind(this, DockView.Destination.FOLLOW_UP)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { VeraState.followUp.trips.collect(::render) }
        }
    }

    private fun render(trips: List<TripEntry>) {
        val today = LocalDate.now()
        val week = TripLog.week(trips, today)
        val month = TripLog.month(trips, today)
        figures(R.id.weekRow1, listOf(count(week) to R.string.trips_count, km(week) to R.string.trips_km))
        figures(R.id.weekRow2, listOf(duration(week) to R.string.trips_time, fuel(week) to R.string.trips_fuel))
        figures(R.id.monthRow, listOf(count(month) to R.string.trips_count, km(month) to R.string.trips_km))
        list.removeAllViews()
        trips.take(MAX_ROWS).forEach { list.addView(row(it)) }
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

    private fun row(trip: TripEntry): View {
        val view = LayoutInflater.from(this).inflate(R.layout.item_trip, list, false)
        val day = trip.date.format(DAY)
        view.findViewById<TextView>(R.id.tripWhen).text = getString(R.string.trips_when, day, trip.start.format(HOUR))
        val parts = listOfNotNull(
            minutes(trip.minutes),
            trip.liters?.let { getString(R.string.trips_liters, FuelSpeech.decimal(it)) },
            trip.amount?.let { getString(R.string.trips_amount, it) },
        )
        view.findViewById<TextView>(R.id.tripDetail).text = parts.joinToString(" · ")
        view.findViewById<TextView>(R.id.tripKm).text = getString(R.string.trips_km_value, FuelSpeech.decimal(trip.km))
        view.setOnLongClickListener {
            AlertDialog.Builder(this)
                .setMessage(getString(R.string.trips_delete, day))
                .setPositiveButton(R.string.trips_delete_ok) { _, _ -> VeraState.followUp.deleteTrip(trip.id) }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
            true
        }
        Motion.pressable(view)
        return view
    }

    private fun count(totals: TripTotals) = totals.count.toString()

    private fun km(totals: TripTotals) = totals.km.roundToInt().toString()

    private fun duration(totals: TripTotals) = minutes(totals.minutes)

    private fun fuel(totals: TripTotals) =
        totals.liters?.let { getString(R.string.trips_liters, FuelSpeech.decimal(it)) } ?: "—"

    private fun minutes(total: Int): String {
        val hours = total / MINUTES_PER_HOUR
        val rest = total % MINUTES_PER_HOUR
        return if (hours == 0) getString(R.string.trips_minutes, rest) else getString(R.string.trips_hours, hours, rest)
    }

    private companion object {
        const val MAX_ROWS = 60
        const val MINUTES_PER_HOUR = 60
        val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH)
        val HOUR: DateTimeFormatter = DateTimeFormatter.ofPattern("HH'h'mm", Locale.FRENCH)
    }
}
