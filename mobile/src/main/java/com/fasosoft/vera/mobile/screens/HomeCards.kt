package com.fasosoft.vera.mobile.screens

import android.view.LayoutInflater
import android.view.View
import androidx.core.content.ContextCompat
import com.fasosoft.vera.core.sync.PhoneCopy
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.data.FollowView
import com.fasosoft.vera.mobile.data.FuelStats
import com.fasosoft.vera.mobile.data.Health
import com.fasosoft.vera.mobile.data.Tone
import com.fasosoft.vera.mobile.data.Urgency
import com.fasosoft.vera.mobile.data.Words
import com.fasosoft.vera.mobile.databinding.ItemDeadlineBinding
import com.fasosoft.vera.mobile.databinding.ScreenHomeBinding
import com.fasosoft.vera.mobile.ui.Icons
import com.fasosoft.vera.mobile.ui.Tones

/** Les cartes de l'accueil, remplies avec la copie de Vera ; une petite icône devant chaque titre (0.12). */
internal object HomeCards {
    private const val DEADLINES = 3
    private const val PERCENT = 100.0
    private const val GAUGE_DELAY_MS = 300L

    /** Dans le mois : en ambre, comme l'assurance de la maquette (« dans 23 jours »). */
    private const val SOON_RANK = 30L

    fun fill(b: ScreenHomeBinding, copy: PhoneCopy, inflater: LayoutInflater) {
        mapOf(
            b.labelFuel to R.drawable.ic_vm_tank,
            b.labelHealth to R.drawable.ic_vm_engine_block,
            b.labelTrip to R.drawable.ic_vm_gauge_speed,
            b.labelCodes to R.drawable.ic_vm_injector,
        ).forEach { (label, icon) -> Icons.label(label, icon) }
        fuel(b, copy)
        health(b, copy)
        trip(b, copy)
        codes(b, copy)
        deadlines(b, copy, inflater)
    }

    private fun fuel(b: ScreenHomeBinding, copy: PhoneCopy) {
        val context = b.root.context
        val level = SyncRead.engine(copy)?.fuelLevelPercent
        val average = FuelStats.average(SyncRead.fills(copy))
        b.fuelValue.text = level?.let { "$it %" } ?: "—"
        b.fuelDetail.text = when {
            average != null -> context.getString(R.string.home_fuel_detail_avg, Words.decimal(average))
            level == null -> context.getString(R.string.home_fuel_unknown)
            else -> ""
        }
        Tones.gauge(b.fuelGauge, (level ?: 0) / PERCENT, Tone.ACCENT, delay = GAUGE_DELAY_MS)
    }

    private fun health(b: ScreenHomeBinding, copy: PhoneCopy) {
        val score = Health.score(SyncRead.tasks(copy), SyncRead.papers(copy), SyncRead.engine(copy))
        b.healthScore.text = score.toString()
        b.healthLabel.text = b.root.context.getString(R.string.home_health_text, Health.label(score))
        b.healthRing.show(score, Tones.color(Health.tone(score)))
    }

    private fun trip(b: ScreenHomeBinding, copy: PhoneCopy) {
        val context = b.root.context
        val last = SyncRead.trips(copy).firstOrNull()
        b.tripValue.text = last?.let { "${Words.decimal(it.km)} km" } ?: "—"
        b.tripDetail.text = when {
            last == null -> context.getString(R.string.home_trip_none)
            last.score != null -> context.getString(R.string.home_trip_detail_value, last.minutes, "${last.score}/10")
            else -> "${last.minutes} min"
        }
    }

    private fun codes(b: ScreenHomeBinding, copy: PhoneCopy) {
        val context = b.root.context
        val engine = SyncRead.engine(copy)
        val codes = engine?.codes.orEmpty()
        val bad = codes.isNotEmpty() || engine?.milOn == true
        b.codesValue.text = when {
            engine == null || !engine.connected && engine.codes == null -> context.getString(R.string.home_codes_unread)
            codes.isEmpty() -> context.getString(R.string.home_codes_none)
            else -> context.getString(R.string.home_codes_count, codes.size)
        }
        b.codesIcon.setImageResource(if (bad) R.drawable.ic_vm_alert else R.drawable.ic_vm_health)
        b.codesIcon.setColorFilter(
            ContextCompat.getColor(context, Tones.color(if (bad) Tone.DANGER else Tone.POSITIVE)),
        )
        b.codesDetail.text = listOfNotNull(
            engine?.coolantC?.let { "$it °C" },
            engine?.voltage?.let { "${Words.decimal(it)} V" },
        ).joinToString(" · ")
    }

    private fun deadlines(b: ScreenHomeBinding, copy: PhoneCopy, inflater: LayoutInflater) {
        val dues = FollowView.dues(SyncRead.tasks(copy), SyncRead.papers(copy), DEADLINES)
        b.deadlinesEmpty.visibility = if (dues.isEmpty()) View.VISIBLE else View.GONE
        dues.forEach { due ->
            val row = ItemDeadlineBinding.inflate(inflater, b.deadlines, true)
            row.deadlineIcon.setImageResource(IconChoice.deadline(due.name, due.paper))
            row.deadlineName.text = due.name
            row.deadlineValue.text = due.text
            val tone = when (due.urgency) {
                Urgency.DUE -> Tone.DANGER
                Urgency.SOON -> Tone.WARNING
                else -> if (due.rank <= SOON_RANK) Tone.WARNING else Tone.NEUTRAL
            }
            Tones.text(row.deadlineValue, tone)
        }
    }
}
