package com.fasosoft.vera.mobile.screens

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import com.fasosoft.vera.core.sync.EngineData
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
import com.fasosoft.vera.mobile.scanner.Pid
import com.fasosoft.vera.mobile.scanner.PidCatalog
import com.fasosoft.vera.mobile.scanner.Scanner
import com.fasosoft.vera.mobile.scanner.ScannerPrefs
import com.fasosoft.vera.mobile.scanner.ScannerState
import com.fasosoft.vera.mobile.scanner.ScannerStatus
import com.fasosoft.vera.mobile.scanner.ScannerWords
import com.fasosoft.vera.mobile.scanner.ToyotaTank
import com.fasosoft.vera.mobile.ui.Icons
import com.fasosoft.vera.mobile.ui.Tones

/**
 * Valeurs en direct et codes défaut de l'écran du boîtier (Vera Mobile 0.9). Les jauges suivent
 * sans animation (une valeur par seconde) ; les codes ne sont redessinés que s'ils changent. Une
 * tuile que la voiture ne remplit jamais cède sa place à une autre valeur qu'elle fournit (0.11).
 * Chaque tuile porte une petite icône devant son titre (0.12).
 */
internal class ScannerLive(private val b: ActivityScannerBinding) {
    private val catalog by lazy { DtcCatalog.loadFrench() }
    private var shownCodes: Any? = Unit
    private val prefs = ScannerPrefs(b.root.context)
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
        val spares = spares(status.supported.ifEmpty { prefs.supported })
        val tiles = spares.mapNotNull { it?.code }.toSet()
        if (tiles != Scanner.tiles) Scanner.tiles = tiles
        val views = listOf(b.speed, b.rpm, b.coolant, b.battery, b.consumption, b.fuel, b.load, b.intake)
        SLOTS.indices.forEach { i ->
            val spare = spares[i]
            if (spare == null) {
                metric(views[i], context.getString(SLOTS[i].label), SLOTS[i].metric(r, engine))
                Icons.label(views[i].metricLabel, SLOTS[i].icon)
            } else {
                metric(views[i], spare.tile, spareMetric(spare, status.values[spare.code]))
                (IconChoice.pid(spare.code) ?: R.drawable.ic_vm_tank.takeIf { spare.code == ToyotaTank.CODE })
                    ?.let { Icons.label(views[i].metricLabel, it) }
                    ?: Icons.lead(views[i].metricLabel, null)
            }
        }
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

    private fun metric(m: ItemMetricBinding, label: String, metric: Metric) {
        m.metricLabel.text = label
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

/** Une tuile du direct : son libellé, les PID qui la remplissent (vide : toujours, comme la batterie). */
private class Slot(val label: Int, pids: String, val icon: Int, val metric: (EngineReadings?, EngineData?) -> Metric) {
    val pids: Set<Int> = pids.split(' ').mapNotNull { it.toIntOrNull(HEX) }.toSet()
}

private val SLOTS = listOf(
    Slot(R.string.scanner_speed, "0D", R.drawable.ic_vm_gauge_speed) { r, _ -> ScannerWords.speed(r) },
    Slot(R.string.scanner_rpm, "0C", R.drawable.ic_vm_gauge_rpm) { r, _ -> ScannerWords.rpm(r) },
    Slot(R.string.engine_coolant, "05", R.drawable.ic_vm_coolant) { _, e -> EngineWords.coolant(e) },
    Slot(R.string.engine_battery, "", R.drawable.ic_vm_car_battery) { _, e -> EngineWords.battery(e) },
    Slot(R.string.scanner_consumption, "5E 10", R.drawable.ic_vm_drop) { r, _ -> ScannerWords.consumption(r) },
    Slot(R.string.scanner_fuel, "2F", R.drawable.ic_vm_tank) { r, _ -> ScannerWords.fuel(r) },
    Slot(R.string.engine_load, "04", R.drawable.ic_vm_engine_block) { _, e -> EngineWords.load(e) },
    Slot(R.string.engine_intake, "0F", R.drawable.ic_vm_air) { _, e -> EngineWords.intake(e) },
)

/** Remplaçants, dans l'ordre : huile, correction d'injection, catalyseur, calculateur, pression, air extérieur… */
private const val SPARES = "5C 07 3C 42 33 46 11 0E"
private const val HEX = 16
private const val FUEL_LEVEL = 0x2F

/**
 * Pour chaque tuile, la valeur qui la remplace si la voiture ne la remplit jamais (0.11) ; null
 * sinon, ou tant que la liste de la voiture n'est pas connue. Sur la Corolla : le réservoir cède
 * sa place à la correction d'injection, sauf si le tableau de bord Toyota le donne (0.21).
 */
internal fun spares(supported: Set<Int>): List<Pid?> {
    if (supported.isEmpty()) return SLOTS.map { null }
    val free = SPARES.split(' ').mapNotNull { it.toIntOrNull(HEX) }
        .filter { it in supported }
        .mapNotNull { code -> PidCatalog.of(code)?.takeIf { it.tile.isNotEmpty() } }
        .toMutableList()
    return SLOTS.map { slot ->
        when {
            slot.pids.isEmpty() || slot.pids.any { it in supported } -> null
            // 0.21 : le réservoir lu au tableau de bord des Toyota reprend la tuile du réservoir
            FUEL_LEVEL in slot.pids && ToyotaTank.CODE in supported -> ToyotaTank.PID
            else -> free.removeFirstOrNull()
        }
    }
}

/** Une valeur de « Toutes les valeurs » en tuile : valeur, unité, jauge ; « non lu » tant qu'elle manque. */
internal fun spareMetric(pid: Pid, value: Double?): Metric = if (value == null) {
    Metric("—", pid.unit, 0.0, "non lu", Tone.NEUTRAL)
} else {
    Metric(
        pid.format(value),
        pid.unit,
        pid.fraction(value),
        pid.tileNote.ifEmpty {
            pid.group.title.lowercase()
        },
        Tone.ACCENT,
    )
}
