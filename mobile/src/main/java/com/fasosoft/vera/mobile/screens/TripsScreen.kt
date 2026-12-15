package com.fasosoft.vera.mobile.screens

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.core.sync.TripData
import com.fasosoft.vera.mobile.AppPrefs
import com.fasosoft.vera.mobile.FoldPrefs
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.data.Carnet
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.Level
import com.fasosoft.vera.mobile.data.TripBook
import com.fasosoft.vera.mobile.data.Words
import com.fasosoft.vera.mobile.databinding.ItemTripBinding
import com.fasosoft.vera.mobile.databinding.ScreenTripsBinding
import com.fasosoft.vera.mobile.motion.rise
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Fold
import com.fasosoft.vera.mobile.ui.FoldRow
import com.fasosoft.vera.mobile.ui.Icons
import com.fasosoft.vera.mobile.ui.Tab
import java.time.LocalDate

/**
 * Trajets (maquette MobileTrajets) : le mois en cours (kilomètres, nombre de trajets, temps au
 * volant, note moyenne), puis tout le carnet, repliable par mois, par semaine ou par jour (Dev Vera
 * Mobile 0.14, planche MobileTrajetsReplis). Chaque partie repliée garde ses totaux ; le niveau
 * choisi et les parties ouvertes sont gardés ([FoldPrefs]). Plus de pro ni perso depuis Vera 0.77.
 * Les lieux ne sont copiés qu'avec l'accord de Vera et du téléphone (Réglages › Lieux des trajets).
 */
internal object TripsScreen {
    fun create(inflater: LayoutInflater, parent: ViewGroup, actions: ScreenActions): View {
        val context = parent.context
        val trips = SyncRead.trips(CopyStore.copy(context))
        if (trips.isEmpty()) return EmptyScreen.create(inflater, parent, Tab.TRIPS, actions)
        val b = ScreenTripsBinding.inflate(inflater, parent, false)
        b.header.headerTitle.setText(Tab.TRIPS.label)
        LinkViews.header(b.header, actions)
        val today = LocalDate.now()
        month(b, trips, today, actions)
        val prefs = FoldPrefs(context)
        val names = listOf(R.string.trips_by_month, R.string.trips_by_week, R.string.trips_by_day)
        b.levels.setItems(names.map(context::getString), prefs.level.ordinal)
        b.levels.onSelect = { index ->
            actions.play(Sound.NAV)
            prefs.level = Level.entries[index]
            carnet(b, inflater, trips, today, actions)
        }
        carnet(b, inflater, trips, today, actions)
        TripSearchView(b, inflater, trips, actions).attach()
        b.placesNote.setText(if (AppPrefs(context).places) R.string.trips_places_on else R.string.trips_places_off)
        listOf(b.weekCard, b.levels, b.carnet).forEachIndexed { i, view -> view.rise(i) }
        return b.root
    }

    /** Carte « Ce mois-ci ». */
    private fun month(b: ScreenTripsBinding, trips: List<TripData>, today: LocalDate, actions: ScreenActions) {
        val context = b.root.context
        val month = Carnet.months(trips).firstOrNull { it.start == today.withDayOfMonth(1) }
        b.weekKm.text = "${Words.thousands(Math.round(month?.km ?: 0.0))} km"
        val count = month?.trips?.size ?: 0
        b.weekPro.text = context.resources.getQuantityString(
            R.plurals.trips_week_count,
            count,
            count,
            TripBook.duration(month?.minutes ?: 0),
        )
        b.weekScore.text = month?.score?.let { "${Words.decimal(it)}/10" } ?: "—"
        Icons.lead(b.weekTitle, R.drawable.ic_vm_trips)
        // 0.18 : « Ce mois-ci » ouvre le bilan du mois
        b.weekCard.isClickable = true
        b.weekCard.setOnClickListener { BilanSheet.show(context, actions) }
    }

    /** Le carnet au niveau choisi ; mois › semaines › jours › trajets, chaque partie créée à l'ouverture. */
    private fun carnet(
        b: ScreenTripsBinding,
        inflater: LayoutInflater,
        trips: List<TripData>,
        today: LocalDate,
        actions: ScreenActions,
    ) {
        val prefs = FoldPrefs(b.root.context)
        val fold = Fold(inflater, prefs.opened(FoldPrefs.TRIPS) ?: Carnet.opened(today)) {
            actions.play(Sound.TAP)
            prefs.open(FoldPrefs.TRIPS, it)
        }
        b.carnet.removeAllViews()
        val levels = Level.entries.drop(prefs.level.ordinal)
        parts(Part(fold, inflater, today), b.carnet, trips, levels, depth = 0)
    }

    /** Ce qu'il faut pour remplir une partie : le pliage, l'inflater et le jour. */
    private class Part(val fold: Fold, val inflater: LayoutInflater, val today: LocalDate)

    private fun parts(part: Part, host: LinearLayout, trips: List<TripData>, levels: List<Level>, depth: Int) {
        val level = levels.firstOrNull() ?: return
        Carnet.of(level, trips).forEach { group ->
            val row = FoldRow(
                group.key,
                depth,
                Carnet.title(group, part.today),
                Carnet.summary(group, withScore = level != Level.DAY),
                Carnet.km(group),
            )
            part.fold.add(host, row) { body ->
                if (level == Level.DAY) {
                    group.trips.forEach { trip(body, part.inflater, it, depth + 1) }
                } else {
                    parts(part, body, group.trips, levels.drop(1), depth + 1)
                }
            }
        }
    }

    fun trip(host: LinearLayout, inflater: LayoutInflater, trip: TripData, depth: Int) {
        val row = ItemTripBinding.inflate(inflater, host, true)
        val density = host.resources.displayMetrics.density
        row.root.setPaddingRelative((depth * INDENT_DP * density).toInt(), 0, 0, 0)
        row.tripKm.text = "${Words.decimal(trip.km)} km"
        row.tripTimes.text = TripBook.times(trip)
        row.tripScore.text = trip.score?.toString() ?: ""
    }

    private const val INDENT_DP = 12
}
