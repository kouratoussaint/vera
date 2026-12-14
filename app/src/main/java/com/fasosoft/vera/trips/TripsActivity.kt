package com.fasosoft.vera.trips

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.feature.followup.FuelSpeech
import com.fasosoft.vera.feature.followup.TripDay
import com.fasosoft.vera.feature.followup.TripEntry
import com.fasosoft.vera.feature.followup.TripFolds
import com.fasosoft.vera.feature.followup.TripLog
import com.fasosoft.vera.feature.followup.TripPeriod
import com.fasosoft.vera.feature.followup.TripPlaces
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.support.ShareKind
import com.fasosoft.vera.support.chooseAndShare
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.Motion
import com.fasosoft.vera.ui.UndoBar
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.expandTouch
import java.time.LocalDate
import kotlinx.coroutines.launch

/**
 * Carnet de trajets (v0.19, v0.29) : bilan de la semaine (v0.60 : avec la note de conduite
 * moyenne) et du mois, kilomètres par jour du mois, trajets regroupés par jour avec un tri au
 * choix ; tous les trajets sont notés dès 100 m.
 *
 * v0.77 (demande du porteur, 14 déc., maquette validée) : plus de pro ni de perso. Un appui sur un
 * trajet affiche son détail à gauche ([TripDetailPanel]) sans masquer la semaine ni le mois ; les
 * trajets sont décalés sous leur jour ; un appui sur un jour le replie ou le déplie ([TripFolds]),
 * « Tout replier / Tout déplier » pour tous.
 */
class TripsActivity : VeraActivity() {
    private lateinit var list: LinearLayout
    private lateinit var preferences: VeraPreferences
    private lateinit var detail: TripDetailPanel
    private var trips: List<TripEntry> = emptyList()
    private var placed: Set<Long> = emptySet()
    private var selected: Long? = null
    private val folds = TripFolds(LocalDate.now())
    private var shownDays: List<LocalDate> = emptyList()
    private val undo by lazy { UndoBar(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_trips)
        preferences = VeraPreferences(this)
        list = findViewById(R.id.tripList)
        detail = TripDetailPanel(this, findViewById(R.id.tripDetailPanel), undo) { select(null) }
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
        findViewById<View>(R.id.tripsFoldAll).setOnClickListener {
            folds.setAll(shownDays, open = !folds.allOpen(shownDays))
            render()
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

    private fun select(id: Long?) {
        selected = id
        render()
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
        val choice = trips.firstOrNull { it.id == selected }
        if (choice == null) selected = null
        summary(choice)
        detail.show(choice, choice != null && choice.id in placed)
        sorts(findViewById(R.id.tripSorts), preferences.tripSort, preferences.tripMerge) { sort, merge ->
            preferences.tripSort = sort
            preferences.tripMerge = merge
            render()
        }
        list.removeAllViews()
        val days = TripLog.days(trips, preferences.tripSort, preferences.tripMerge).take(MAX_DAYS)
        shownDays = days.map { it.date }
        days.forEach { day ->
            val open = folds.isOpen(day.date)
            list.addView(dayHeader(day, open))
            if (open) day.trips.forEach { list.addView(row(it)) }
        }
        findViewById<TextView>(R.id.tripsFoldAll).apply {
            visibility = if (days.isEmpty()) View.GONE else View.VISIBLE
            setText(if (folds.allOpen(shownDays)) R.string.trips_fold_all else R.string.trips_unfold_all)
        }
        findViewById<View>(R.id.tripEmpty).visibility = if (trips.isEmpty()) View.VISIBLE else View.GONE
    }

    /** Semaine et mois côte à côte, graphique du mois (le jour du trajet choisi à l'accent). */
    private fun summary(choice: TripEntry?) {
        val today = LocalDate.now()
        val week = TripLog.week(trips, today)
        val month = TripLog.month(trips, today)
        findViewById<TextView>(R.id.weekKm).text = getString(R.string.trips_km_value, TripTexts.km(week.km))
        // v0.60 : note de conduite moyenne de la semaine (trajets avec bilan)
        findViewById<TextView>(R.id.weekMore).text = listOfNotNull(
            count(week.count),
            TripTexts.duration(this, week.minutes),
            week.score?.let { getString(R.string.trips_score, FuelSpeech.decimal(it)) },
        ).joinToString(" · ")
        findViewById<TextView>(R.id.monthKm).text = getString(R.string.trips_km_value, TripTexts.km(month.km))
        findViewById<TextView>(R.id.monthMore).text = listOfNotNull(
            count(month.count),
            TripTexts.duration(this, month.minutes),
            month.liters?.let { TripTexts.liters(this, it) },
            month.amount?.let { getString(R.string.trips_amount, it) },
        ).joinToString(" · ")
        findViewById<DailyBarsView>(R.id.tripChart).apply {
            setValues(TripLog.daily(trips, today).map { it.second })
            highlight = choice?.date?.takeIf { it.month == today.month && it.year == today.year }?.dayOfMonth
        }
    }

    private fun count(value: Int) = resources.getQuantityString(R.plurals.trips_count_value, value, value)

    private fun dayHeader(day: TripDay, open: Boolean): View {
        val view = LayoutInflater.from(this).inflate(R.layout.item_trip_day, list, false)
        val title = TripTexts.day(day.date)
        view.findViewById<TextView>(R.id.dayTitle).text = title
        val detail = listOfNotNull(
            getString(
                R.string.trips_day_detail,
                count(day.totals.count),
                TripTexts.km(day.totals.km),
                TripTexts.duration(this, day.totals.minutes),
            ),
            day.totals.amount?.let { getString(R.string.trips_amount, it) },
        ).joinToString(" · ")
        view.findViewById<TextView>(R.id.dayDetail).text = detail
        view.findViewById<ImageView>(R.id.dayChevron).rotation = if (open) 0f else CLOSED_ANGLE
        view.contentDescription =
            getString(if (open) R.string.trips_day_open_cd else R.string.trips_day_closed_cd, title, detail)
        view.setOnClickListener {
            folds.toggle(day.date)
            render()
        }
        return view
    }

    private fun row(trip: TripEntry): View {
        val view = LayoutInflater.from(this).inflate(R.layout.item_trip, list, false)
        val hours = TripTexts.hours(this, trip)
        view.findViewById<TextView>(R.id.tripWhen).text = hours
        val detail = listOfNotNull(
            TripTexts.duration(this, trip.minutes),
            trip.liters?.let { TripTexts.liters(this, it) },
            trip.amount?.let { getString(R.string.trips_amount, it) },
            trip.score?.let { getString(R.string.trips_score_row, it) },
        ).joinToString(" · ")
        view.findViewById<TextView>(R.id.tripDetail).text = detail
        val km = getString(R.string.trips_km_value, TripTexts.km(trip.km))
        view.findViewById<TextView>(R.id.tripKm).text = km
        view.findViewById<View>(R.id.tripPin).visibility = if (trip.id in placed) View.VISIBLE else View.GONE
        view.findViewById<View>(R.id.tripCard).apply {
            isSelected = trip.id == selected
            contentDescription = getString(R.string.trips_row_cd, hours, km, detail)
            setOnClickListener { select(trip.id) }
            Motion.pressable(this)
        }
        return view
    }

    private companion object {
        const val MAX_DAYS = 90
        const val CLOSED_ANGLE = -90f
    }
}
