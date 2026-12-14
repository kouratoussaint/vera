package com.fasosoft.vera.mobile.screens

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.ColorRes
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.core.sync.TripData
import com.fasosoft.vera.mobile.AppPrefs
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.TripBook
import com.fasosoft.vera.mobile.data.Words
import com.fasosoft.vera.mobile.databinding.ItemTripBinding
import com.fasosoft.vera.mobile.databinding.ScreenTripsBinding
import com.fasosoft.vera.mobile.databinding.ViewListCardBinding
import com.fasosoft.vera.mobile.motion.rise
import com.fasosoft.vera.mobile.ui.Icons
import com.fasosoft.vera.mobile.ui.Tab
import java.time.LocalDate

/**
 * Trajets (maquette MobileTrajets) : la semaine (kilomètres, nombre de trajets et temps au volant,
 * note moyenne ; plus de part pro depuis Vera 0.77), puis le carnet jour par jour, avec la note de
 * conduite (pro ou perso seulement sur une ancienne copie). Icônes (0.13). Les lieux ne sont copiés qu'avec l'accord
 * de Vera et du téléphone (Réglages › Lieux des trajets).
 */
internal object TripsScreen {
    private const val DAYS_SHOWN = 14

    fun create(inflater: LayoutInflater, parent: ViewGroup, actions: ScreenActions): View {
        val context = parent.context
        val trips = SyncRead.trips(CopyStore.copy(context))
        if (trips.isEmpty()) return EmptyScreen.create(inflater, parent, Tab.TRIPS, actions)
        val b = ScreenTripsBinding.inflate(inflater, parent, false)
        b.header.headerTitle.setText(Tab.TRIPS.label)
        LinkViews.header(b.header, actions)
        val today = LocalDate.now()
        val week = TripBook.week(trips, today)
        b.weekKm.text = "${Words.thousands(Math.round(week.km))} km"
        b.weekPro.text = context.resources.getQuantityString(
            R.plurals.trips_week_count,
            week.count,
            week.count,
            TripBook.duration(week.minutes),
        )
        Icons.lead(b.weekTitle, R.drawable.ic_vm_trips)
        b.weekScore.text = week.score?.let { "${Words.decimal(it)}/10" } ?: "—"
        b.weekCard.rise(0)
        TripBook.days(trips, today, DAYS_SHOWN).forEachIndexed { i, day ->
            val card = ViewListCardBinding.inflate(inflater, b.days, true)
            card.cardTitle.text = day.title
            Icons.lead(card.cardTitle, R.drawable.ic_vm_clock)
            day.trips.forEach { trip(card, inflater, it) }
            card.root.rise(i + 1)
        }
        b.placesNote.setText(if (AppPrefs(context).places) R.string.trips_places_on else R.string.trips_places_off)
        return b.root
    }

    private fun trip(card: ViewListCardBinding, inflater: LayoutInflater, trip: TripData) {
        val row = ItemTripBinding.inflate(inflater, card.cardRows, true)
        row.tripKm.text = "${Words.decimal(trip.km)} km"
        row.tripTimes.text = TripBook.times(trip)
        when (trip.purpose) {
            TripBook.PRO -> purpose(row, R.string.trips_pro_tag, R.color.vm_badge_pro)
            TripBook.PERSO -> purpose(row, R.string.trips_perso_tag, R.color.vm_badge_perso)
            else -> row.tripPurpose.visibility = View.GONE
        }
        row.tripScore.text = trip.score?.toString() ?: ""
    }

    /** Pastille pro (cyan clair) ou perso (violet clair), texte sombre, comme la maquette. */
    private fun purpose(row: ItemTripBinding, label: Int, @ColorRes color: Int) {
        row.tripPurpose.setText(label)
        row.tripPurpose.backgroundTintList = ColorStateList.valueOf(row.root.context.getColor(color))
    }
}
