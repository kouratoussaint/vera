package com.fasosoft.vera.mobile.screens

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import com.fasosoft.vera.feature.obd.DtcCatalog
import com.fasosoft.vera.feature.obd.EngineReadings
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.data.Ages
import com.fasosoft.vera.mobile.data.EngineWords
import com.fasosoft.vera.mobile.data.Metric
import com.fasosoft.vera.mobile.data.Tone
import com.fasosoft.vera.mobile.databinding.ActivityScannerBinding
import com.fasosoft.vera.mobile.databinding.ItemMetricBinding
import com.fasosoft.vera.mobile.scanner.CodeRead
import com.fasosoft.vera.mobile.scanner.ScannerState
import com.fasosoft.vera.mobile.scanner.ScannerStatus
import com.fasosoft.vera.mobile.scanner.ScannerWords
import com.fasosoft.vera.mobile.ui.Tones

/**
 * Valeurs en direct et codes défaut de l'écran du boîtier (Vera Mobile 0.9). Les jauges suivent
 * sans animation (une valeur par seconde) ; les codes ne sont redessinés que s'ils changent.
 */
internal class ScannerLive(private val b: ActivityScannerBinding) {
    private val catalog by lazy { DtcCatalog.loadFrench() }
    private var shownCodes: Any? = Unit
    private var lastRaw: EngineReadings? = null
    private var lastAt: Long? = null
    private var shown: EngineReadings? = null

    fun show(status: ScannerStatus) {
        val context = b.root.context
        val r = held(status)
        b.readAt.text = when {
            status.state == ScannerState.WAITING_CAR -> context.getString(R.string.scanner_waiting_detail)
            status.readAt != null -> context.getString(R.string.scanner_read_at, Ages.clock(status.readAt))
            else -> context.getString(R.string.scanner_not_read)
        }
        val engine = ScannerWords.engine(r)
        listOf(
            Triple(b.speed, R.string.scanner_speed, ScannerWords.speed(r)),
            Triple(b.rpm, R.string.scanner_rpm, ScannerWords.rpm(r)),
            Triple(b.coolant, R.string.engine_coolant, EngineWords.coolant(engine)),
            Triple(b.battery, R.string.engine_battery, EngineWords.battery(engine)),
            Triple(b.consumption, R.string.scanner_consumption, ScannerWords.consumption(r)),
            Triple(b.fuel, R.string.scanner_fuel, ScannerWords.fuel(r)),
            Triple(b.load, R.string.engine_load, EngineWords.load(engine)),
            Triple(b.intake, R.string.engine_intake, EngineWords.intake(engine)),
        ).forEach { (view, label, metric) -> metric(view, label, metric) }
        b.values.alpha = if (status.connected) 1f else DIMMED
        codes(status)
    }

    /** Le relevé à montrer : une valeur perdue une fois garde la précédente ([ScannerWords.hold]). */
    private fun held(status: ScannerStatus): EngineReadings? {
        val raw = status.readings
        if (raw == null) {
            lastRaw = null
            shown = null
        } else if (status.readAt != lastAt) {
            shown = ScannerWords.hold(lastRaw, raw)
            lastRaw = raw
        }
        lastAt = status.readAt
        return shown
    }

    private fun metric(m: ItemMetricBinding, label: Int, metric: Metric) {
        m.metricLabel.setText(label)
        m.metricValue.text = metric.value
        m.metricUnit.text = metric.unit
        m.metricState.text = metric.state
        val track = m.metricGauge.parent as LinearLayout
        track.weightSum = STEPS
        m.metricGauge.layoutParams = (m.metricGauge.layoutParams as LinearLayout.LayoutParams).apply {
            weight = (metric.fraction.coerceIn(0.0, 1.0) * STEPS).toFloat()
        }
        val color = ContextCompat.getColor(m.root.context, Tones.color(metric.tone))
        m.metricGauge.backgroundTintList = ColorStateList.valueOf(color)
    }

    private fun codes(status: ScannerStatus) {
        b.readCodes.isEnabled = status.connected && !status.readingCodes
        b.readCodes.alpha = if (b.readCodes.isEnabled) 1f else DIMMED
        val key = listOf(status.codes, status.readingCodes, status.codesFailed)
        if (key == shownCodes) return
        shownCodes = key
        val list = b.codesList
        list.removeAllViews()
        val read = status.codes
        when {
            status.readingCodes -> Rows.note(list, R.string.scanner_codes_reading)
            status.codesFailed -> Rows.note(list, R.string.scanner_codes_failed)
            read == null -> Rows.note(list, R.string.scanner_codes_hint)
            else -> lines(read)
        }
    }

    private fun lines(read: CodeRead) {
        val context = b.root.context
        val inflater = LayoutInflater.from(context)
        val list = b.codesList
        if (read.milOn) {
            val mil =
                Line(
                    R.drawable.ic_vm_alert,
                    Tone.DANGER,
                    context.getString(R.string.engine_mil),
                    context.getString(R.string.engine_mil_detail),
                )
            Rows.line(list, inflater, mil)
        }
        read.stored.forEach { code ->
            val dtc = catalog.explain(code)
            val detail = if (dtc.serious) context.getString(R.string.scanner_code_serious) else null
            Rows.line(list, inflater, Line(R.drawable.ic_vm_alert, Tone.DANGER, "$code · ${dtc.description}", detail))
        }
        read.pending.forEach { code ->
            val title = "$code · ${catalog.explain(code).description}"
            Rows.line(
                list,
                inflater,
                Line(R.drawable.ic_vm_pending, Tone.WARNING, title, context.getString(R.string.scanner_code_pending)),
            )
        }
        if (read.stored.isEmpty() && read.pending.isEmpty() && !read.milOn) {
            val detail = context.getString(R.string.scanner_codes_none_detail, Ages.clock(read.at))
            Rows.line(
                list,
                inflater,
                Line(R.drawable.ic_vm_health, Tone.POSITIVE, context.getString(R.string.scanner_codes_none), detail),
            )
        }
        list.visibility = View.VISIBLE
    }

    private companion object {
        const val STEPS = 100f
        const val DIMMED = 0.5f
    }
}
