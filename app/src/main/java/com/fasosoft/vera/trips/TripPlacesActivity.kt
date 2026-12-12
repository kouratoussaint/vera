package com.fasosoft.vera.trips

import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.fasosoft.vera.R
import com.fasosoft.vera.data.followup.deletePoints
import com.fasosoft.vera.data.followup.points
import com.fasosoft.vera.databinding.ActivityReadingBinding
import com.fasosoft.vera.feature.followup.TrackPoint
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.Reading
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.views.TrackView
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.launch

/**
 * Lieux d'un trajet (v0.62) : le tracé (ou le trait du départ à l'arrivée), les coordonnées du
 * départ et de l'arrivée, à ouvrir dans l'appli de navigation, et l'effacement. Tout reste sur
 * l'autoradio ; aucune adresse n'est cherchée sur internet.
 */
class TripPlacesActivity : VeraActivity() {
    private lateinit var reading: Reading

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityReadingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        reading = Reading(this, binding, DockView.Destination.CAR)
        reading.title(R.string.trip_places_screen)
        val id = intent.getLongExtra(EXTRA_TRIP, -1)
        lifecycleScope.launch { render(id, VeraState.followUp.points(id)) }
    }

    private fun render(id: Long, points: List<TrackPoint>) {
        reading.clear()
        reading.paragraph(intent.getStringExtra(EXTRA_TITLE).orEmpty())
        if (points.isEmpty()) {
            reading.paragraph(getString(R.string.trip_places_none))
            return
        }
        val track = TrackView(this).apply { this.points = points }
        reading.binding.content.addView(
            track,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(TRACK_DP).toInt()),
        )
        place(R.string.trip_places_start, points.first())
        if (points.size > 1) place(R.string.trip_places_end, points.last())
        reading.row(getString(R.string.trip_places_delete), getString(R.string.trip_places_delete_detail))
            .setOnClickListener {
                AlertDialog.Builder(this)
                    .setMessage(R.string.trip_places_delete_confirm)
                    .setPositiveButton(R.string.trip_places_delete) { _, _ ->
                        lifecycleScope.launch {
                            VeraState.followUp.deletePoints(id)
                            finish()
                        }
                    }
                    .setNegativeButton(R.string.follow_up_cancel, null)
                    .show()
            }
    }

    /** Une ligne par lieu ; un appui l'ouvre dans l'appli de navigation (cartes hors ligne). */
    private fun place(label: Int, point: TrackPoint) {
        val name = getString(label)
        reading.row(name, getString(R.string.trip_places_coordinates, coordinates(point)), R.attr.veraText)
            .setOnClickListener {
                val uri = Uri.parse("geo:${point.latitude},${point.longitude}?q=${point.latitude},${point.longitude}")
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(this, R.string.trip_places_no_map, Toast.LENGTH_LONG).show()
                }
            }
    }

    companion object {
        private const val EXTRA_TRIP = "trip"
        private const val EXTRA_TITLE = "title"
        private const val TRACK_DP = 300f

        fun open(context: Context, tripId: Long, title: String) {
            context.startActivity(
                Intent(
                    context,
                    TripPlacesActivity::class.java,
                ).putExtra(EXTRA_TRIP, tripId).putExtra(EXTRA_TITLE, title),
            )
        }

        /** « 12,37140° N · 1,51970° O ». */
        fun coordinates(point: TrackPoint): String {
            val lat = String.format(
                Locale.FRENCH,
                "%.5f° %s",
                abs(point.latitude),
                if (point.latitude >=
                    0
                ) {
                    "N"
                } else {
                    "S"
                },
            )
            val lon = String.format(
                Locale.FRENCH,
                "%.5f° %s",
                abs(point.longitude),
                if (point.longitude >=
                    0
                ) {
                    "E"
                } else {
                    "O"
                },
            )
            return "$lat · $lon"
        }
    }
}
