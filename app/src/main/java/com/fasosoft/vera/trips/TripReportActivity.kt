package com.fasosoft.vera.trips

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.ActivityReadingBinding
import com.fasosoft.vera.feature.assistant.trip.TripReport
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.support.DiagnosticLog
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.Formats
import com.fasosoft.vera.ui.Reading
import com.fasosoft.vera.ui.VeraActivity
import java.time.format.DateTimeFormatter

/**
 * Bilan de fin de trajet (v0.55) : distance, durée, vitesse moyenne, carburant, alertes de vitesse,
 * gestes brusques et note sur 10. S'ouvre tout seul à l'arrivée (réglable ici même) et se referme
 * après [AUTO_CLOSE_MS] ; sinon depuis la ligne de trajet de l'accueil ou « bilan du trajet ».
 */
class TripReportActivity : VeraActivity() {
    private lateinit var reading: Reading
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityReadingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        reading = Reading(this, binding, DockView.Destination.CAR)
        reading.title(R.string.trip_report_title)
        reading.action(R.string.trip_report_close) { finish() }
        if (intent.getBooleanExtra(EXTRA_AUTO, false)) handler.postDelayed({ finish() }, AUTO_CLOSE_MS)
        render()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun render() {
        reading.clear()
        val report = VeraState.lastTrip.value
        if (report == null) {
            reading.paragraph(getString(R.string.trip_report_none))
        } else {
            show(report)
        }
        val preferences = VeraPreferences(this)
        reading.section(getString(R.string.trip_report_setting))
        reading.row(
            getString(R.string.trip_report_auto),
            getString(if (preferences.tripReportAuto) R.string.trip_report_auto_on else R.string.trip_report_auto_off),
            if (preferences.tripReportAuto) R.attr.veraPositive else R.attr.veraTextSecondary,
        ).setOnClickListener {
            preferences.tripReportAuto = !preferences.tripReportAuto
            render()
        }
    }

    private fun show(report: TripReport) {
        reading.row(
            getString(R.string.trip_report_score),
            getString(R.string.trip_report_score_value, report.score),
            scoreColor(report.score),
        )
        reading.section(getString(R.string.trip_report_ended, report.endedAt.format(TIME)))
        reading.row(getString(R.string.trip_report_distance), Formats.decimal(report.km) + " km")
        reading.row(getString(R.string.trip_report_duration), getString(R.string.trip_report_minutes, report.minutes))
        report.averageKmh?.let { reading.row(getString(R.string.trip_report_average), "$it km/h") }
        report.liters?.let { liters ->
            val text = report.amount?.let { getString(R.string.trip_report_fuel_cost, Formats.decimal(liters), it) }
                ?: getString(R.string.trip_report_fuel, Formats.decimal(liters))
            reading.row(getString(R.string.trip_report_fuel_title), text)
        }
        reading.row(
            getString(R.string.trip_report_alerts),
            resources.getQuantityString(R.plurals.trip_report_alerts_value, report.speedAlerts, report.speedAlerts),
            if (report.speedAlerts == 0) R.attr.veraPositive else R.attr.veraWarning,
        )
        val eco = report.eco
        reading.row(
            getString(R.string.trip_report_driving),
            if (eco.total == 0) {
                getString(R.string.trip_report_driving_smooth)
            } else {
                getString(R.string.trip_report_driving_value, eco.hardAccelerations, eco.hardBrakings, eco.highRevs)
            },
            if (eco.total == 0) R.attr.veraPositive else R.attr.veraWarning,
        )
        reading.paragraph(getString(R.string.trip_report_privacy))
    }

    private fun scoreColor(score: Int): Int = when {
        score >= GOOD_SCORE -> R.attr.veraPositive
        score >= FAIR_SCORE -> R.attr.veraWarning
        else -> R.attr.veraDanger
    }

    companion object {
        private const val EXTRA_AUTO = "auto"
        private const val AUTO_CLOSE_MS = 60_000L
        private const val GOOD_SCORE = 8
        private const val FAIR_SCORE = 5
        private val TIME = DateTimeFormatter.ofPattern("HH:mm")

        /** À l'arrivée, si le conducteur le veut : le bilan s'ouvre une minute par-dessus l'écran. */
        fun showAtArrival(context: Context) {
            if (!VeraPreferences(context).tripReportAuto) return
            DiagnosticLog.info(Area.APP, "Trajet : bilan affiché à l'arrivée")
            context.startActivity(
                Intent(context, TripReportActivity::class.java)
                    .putExtra(EXTRA_AUTO, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            )
        }
    }
}
