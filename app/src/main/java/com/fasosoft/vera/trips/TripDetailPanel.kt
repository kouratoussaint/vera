package com.fasosoft.vera.trips

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.data.followup.points
import com.fasosoft.vera.data.followup.restoreTrip
import com.fasosoft.vera.feature.followup.FuelSpeech
import com.fasosoft.vera.feature.followup.TrackPoint
import com.fasosoft.vera.feature.followup.TripEntry
import com.fasosoft.vera.feature.followup.TripRoute
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.support.DiagnosticLog
import com.fasosoft.vera.ui.UndoBar
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.views.TrackView
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * v0.77 : détail du trajet touché dans le carnet, à gauche, sous la semaine et le mois. Distance,
 * durée, vitesse moyenne, carburant (et L/100, coût), note, aperçu du tracé (appui : les lieux en
 * grand), « Voir sur Maps » (itinéraire par le départ, l'arrivée et quelques points du tracé) et
 * « Effacer » (avec « Annuler » 5 s). [onClose] vide la sélection.
 */
internal class TripDetailPanel(
    private val activity: VeraActivity,
    private val root: View,
    private val undo: UndoBar,
    private val onClose: () -> Unit,
) {
    private val track = root.findViewById<TrackView>(R.id.detailTrack)
    private val noPlaces = root.findViewById<View>(R.id.detailNoPlaces)
    private val maps = root.findViewById<View>(R.id.detailMaps)
    private var points: List<TrackPoint> = emptyList()
    private var loading: Job? = null

    init {
        root.findViewById<View>(R.id.detailClose).setOnClickListener { onClose() }
    }

    /** [trip] null : rien de choisi. */
    fun show(trip: TripEntry?, placed: Boolean) {
        root.findViewById<View>(R.id.detailEmpty).visibility = if (trip == null) View.VISIBLE else View.GONE
        root.findViewById<View>(R.id.detailContent).visibility = if (trip == null) View.GONE else View.VISIBLE
        if (trip == null) return
        val hours = TripTexts.hours(activity, trip)
        text(R.id.detailWhen, activity.getString(R.string.trips_detail_when, TripTexts.day(trip.date), hours))
        text(R.id.detailKm, TripTexts.km(trip.km))
        text(R.id.detailMinutes, trip.minutes.toString())
        text(R.id.detailSpeed, trip.speed()?.let(FuelSpeech::decimal) ?: "—")
        text(R.id.detailMore, more(trip))
        places(trip, placed, hours)
        root.findViewById<View>(R.id.detailDelete).setOnClickListener {
            onClose()
            VeraState.followUp.deleteTrip(trip.id)
            undo.show(activity.getString(R.string.trips_deleted, TripTexts.day(trip.date), hours)) {
                VeraState.followUp.restoreTrip(trip)
            }
        }
    }

    /** « Carburant 1,1 L · 13,9 L/100 · 900 F · note 10/10 ». */
    private fun more(trip: TripEntry): String = listOfNotNull(
        trip.liters?.let { liters ->
            activity.getString(
                R.string.trips_detail_fuel,
                listOfNotNull(
                    TripTexts.liters(activity, liters),
                    trip.per100()?.let { activity.getString(R.string.trips_detail_per100, FuelSpeech.decimal(it)) },
                ).joinToString(" · "),
            )
        },
        trip.amount?.let { activity.getString(R.string.trips_detail_cost, it) },
        trip.score?.let { activity.getString(R.string.trips_detail_score, it) },
    ).joinToString(" · ")

    private fun places(trip: TripEntry, placed: Boolean, hours: String) {
        loading?.cancel()
        points = emptyList()
        track.points = emptyList()
        track.visibility = if (placed) View.VISIBLE else View.GONE
        noPlaces.visibility = if (placed) View.GONE else View.VISIBLE
        maps.isEnabled = false
        maps.alpha = DISABLED
        track.contentDescription = activity.getString(R.string.trips_detail_track_cd)
        track.setOnClickListener {
            TripPlacesActivity.open(activity, trip.id, "${TripTexts.day(trip.date)}, $hours")
        }
        maps.setOnClickListener { openMaps() }
        if (!placed) return
        loading = activity.lifecycleScope.launch {
            points = VeraState.followUp.points(trip.id)
            track.points = points
            track.contentDescription = activity.getString(R.string.trips_detail_track_cd)
            maps.isEnabled = points.isNotEmpty()
            maps.alpha = if (points.isNotEmpty()) 1f else DISABLED
        }
    }

    /** Google Maps d'abord, sinon toute appli qui ouvre le lien ; aucune position au journal. */
    private fun openMaps() {
        val url = TripRoute.mapsUrl(points) ?: return
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        val opened = listOf(Intent(view).setPackage(MAPS), view).any {
            try {
                activity.startActivity(it)
                true
            } catch (_: ActivityNotFoundException) {
                false
            }
        }
        if (opened) {
            DiagnosticLog.info(Area.APP, "Carnet : trajet montré dans Maps (${points.size} position(s) passées)")
        } else {
            Toast.makeText(activity, R.string.trips_maps_none, Toast.LENGTH_LONG).show()
        }
    }

    private fun text(id: Int, value: String) {
        root.findViewById<TextView>(id).text = value
    }

    private companion object {
        const val MAPS = "com.google.android.apps.maps"
        const val DISABLED = 0.45f
        const val MINUTES_PER_HOUR = 60.0
        const val HUNDRED_KM = 100.0

        fun TripEntry.speed(): Double? = if (minutes > 0) km / (minutes / MINUTES_PER_HOUR) else null

        fun TripEntry.per100(): Double? = liters?.takeIf { km > 0 && it > 0 }?.let { it / km * HUNDRED_KM }
    }
}
