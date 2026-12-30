package com.fasosoft.vera.obd

import android.content.res.ColorStateList
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.obd.DtcCatalog
import com.fasosoft.vera.feature.obd.EngineReadings
import com.fasosoft.vera.feature.obd.Readiness
import com.fasosoft.vera.service.ObdStatus
import com.fasosoft.vera.service.ObdUiState
import com.fasosoft.vera.service.Sensor
import com.fasosoft.vera.ui.Formats
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.home.SpanSet
import com.fasosoft.vera.ui.panel
import com.fasosoft.vera.ui.stateColor
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.ui.themeDimension
import com.fasosoft.vera.ui.themeFont
import com.fasosoft.vera.ui.views.SparklineView

/** Ce que l'écran Moteur affiche : état du boîtier, relevés, codes et tests, capteurs choisis. */
data class EngineUi(
    val obd: ObdUiState,
    val protocol: String?,
    val chosen: List<Sensor>,
    val tripAverage: Double?,
    val fillAverage: Double?,
    val rangeKm: Int?,
)

/** Un capteur tel qu'il s'affiche : valeur, unité, couleur et note. */
private data class SensorView(
    val sensor: Sensor,
    val value: String,
    @StringRes val unit: Int,
    @AttrRes val color: Int,
    val note: String,
)

/**
 * Écran Moteur (maquette CarboneDiagnostic) : six capteurs en courbe, code défaut expliqué,
 * tests antipollution. Même structure dans les trois thèmes, avec leurs couleurs et polices.
 */
class EngineScreen(private val root: View, private val catalog: DtcCatalog) {
    private val context = root.context
    private val tiles = listOf(R.id.sensor1, R.id.sensor2, R.id.sensor3, R.id.sensor4, R.id.sensor5, R.id.sensor6)
        .map { root.findViewById<View>(it) }

    fun render(ui: EngineUi) {
        status(ui)
        val shown = sensors(ui)
        root.findViewById<View>(R.id.engineGrid).visibility = if (shown.isEmpty()) View.GONE else View.VISIBLE
        root.findViewById<View>(R.id.engineEmpty).visibility = if (shown.isEmpty()) View.VISIBLE else View.GONE
        root.findViewById<TextView>(R.id.engineEmptyText).setText(
            if (ui.obd.status == ObdStatus.NO_CAR) R.string.engine_empty_waiting else R.string.engine_empty_off,
        )
        tiles.forEachIndexed { index, tile ->
            val sensor = shown.getOrNull(index)
            tile.visibility = if (sensor == null) View.GONE else View.VISIBLE
            sensor?.let { tile(tile, it, ui.obd.history[it.sensor].orEmpty()) }
        }
        root.findViewById<View>(R.id.engineRow2).visibility = if (shown.size > ROW) View.VISIBLE else View.GONE
        CodeCard(root, catalog).render(ui.obd)
        ReadinessCard(root).render(ui.obd.readiness)
    }

    private fun status(ui: EngineUi) {
        val (text, color) = when (ui.obd.status) {
            ObdStatus.CONNECTED ->
                context.getString(
                    R.string.engine_status_connected,
                    ui.protocol ?: context.getString(R.string.engine_protocol_auto),
                ) to
                    R.attr.veraPositiveStrong
            ObdStatus.CONNECTING -> context.getString(R.string.engine_status_connecting) to R.attr.veraWarning
            ObdStatus.NO_CAR -> context.getString(R.string.engine_status_no_car) to R.attr.veraWarning
            ObdStatus.UNREACHABLE -> context.getString(R.string.engine_status_unreachable) to R.attr.veraDanger
            ObdStatus.NO_PERMISSION -> context.getString(R.string.engine_status_permission) to R.attr.veraDanger
            ObdStatus.NOT_CONFIGURED -> context.getString(R.string.engine_status_none) to R.attr.veraTextMuted
            ObdStatus.OFF -> context.getString(R.string.engine_status_off) to R.attr.veraTextMuted
        }
        root.findViewById<TextView>(R.id.engineStatus).text = text
        root.findViewById<View>(R.id.engineDot).backgroundTintList = ColorStateList.valueOf(context.themeColor(color))
    }

    /** Capteurs disponibles, dans l'ordre choisi, six au plus. */
    private fun sensors(ui: EngineUi): List<SensorView> {
        val readings = ui.obd.snapshot.readings?.takeIf { ui.obd.status == ObdStatus.CONNECTED } ?: return emptyList()
        return ui.chosen.mapNotNull { view(it, readings, ui) }.take(MAX_TILES)
    }

    private fun view(sensor: Sensor, r: EngineReadings, ui: EngineUi): SensorView? = when (sensor) {
        Sensor.RPM, Sensor.COOLANT, Sensor.BATTERY, Sensor.LOAD -> engineView(sensor, r)
        else -> otherView(sensor, r, ui)
    }

    /** Régime, liquide, batterie, charge : valeur et note selon les seuils du moteur. */
    private fun engineView(sensor: Sensor, r: EngineReadings): SensorView? = when (sensor) {
        Sensor.RPM -> r.rpm?.let {
            SensorView(sensor, Formats.grouped(it), R.string.home_unit_rpm, rpmColor(it), note(rpmNote(it)))
        }
        Sensor.COOLANT -> r.coolantC?.let {
            SensorView(sensor, "$it", R.string.home_unit_celsius, coolantColor(it), note(coolantNote(it)))
        }
        Sensor.BATTERY -> r.voltage?.let { v ->
            val (note, color) = batteryState(v, (r.rpm ?: 0) > 0)
            SensorView(sensor, Formats.decimal(v), R.string.home_unit_volt, color, note(note))
        }
        else -> r.loadPercent?.let {
            SensorView(sensor, "$it", R.string.unit_percent, loadColor(it), note(loadNote(it)))
        }
    }

    /** Consommation, air d'admission, réservoir, air extérieur. */
    private fun otherView(sensor: Sensor, r: EngineReadings, ui: EngineUi): SensorView? = when (sensor) {
        // v1.1.0 : sous 20 km/h, les litres par heure plutôt qu'une valeur aux 100 km démesurée
        Sensor.CONSUMPTION -> r.instantL100?.let {
            SensorView(sensor, Formats.decimal(it), R.string.unit_l100, R.attr.veraAccent, averageNote(ui))
        } ?: r.fuelRateLh?.let {
            SensorView(sensor, Formats.decimal(it), R.string.unit_lh, R.attr.veraAccent, averageNote(ui))
        }
        Sensor.INTAKE -> r.intakeC?.let {
            val note = if (it >= HOT_AIR_C) R.string.note_hot_air else R.string.note_normal
            SensorView(sensor, "$it", R.string.home_unit_celsius, R.attr.veraTextSecondary, note(note))
        }
        Sensor.FUEL_LEVEL -> r.fuelLevelPercent?.let {
            val range = ui.rangeKm?.let { km -> context.getString(R.string.note_range, Formats.km(km)) }.orEmpty()
            SensorView(sensor, "$it", R.string.unit_percent, R.attr.veraAccent, range)
        }
        else -> r.ambientC?.let { SensorView(sensor, "$it", R.string.home_unit_celsius, R.attr.veraTextSecondary, "") }
    }

    private fun averageNote(ui: EngineUi): String =
        ui.tripAverage?.let { context.getString(R.string.note_trip_average, Formats.decimal(it)) }
            ?: ui.fillAverage?.let { context.getString(R.string.note_fill_average, Formats.decimal(it)) }.orEmpty()

    private fun note(@StringRes text: Int) = context.getString(text)

    private fun tile(tile: View, sensor: SensorView, history: List<Double>) {
        val color = context.themeColor(sensor.color)
        tile.findViewById<TextView>(R.id.sensorLabel).setText(sensor.sensor.label())
        tile.findViewById<ImageView>(R.id.sensorIcon).setImageResource(sensor.sensor.icon())
        tile.findViewById<TextView>(R.id.sensorValue).text = SpannableStringBuilder(sensor.value).append(" ").append(
            context.getString(sensor.unit),
            SpanSet(
                context.themeFont(R.attr.veraFontNumbersRegular),
                context.dp(UNIT_SP).toInt(),
                context.themeColor(R.attr.veraTextSecondary),
            ),
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        tile.findViewById<SparklineView>(R.id.sensorCurve).setValues(history, color)
        tile.findViewById<TextView>(R.id.sensorNote).apply {
            text = sensor.note
            stateColor(sensor.color)
            visibility = if (sensor.note.isEmpty()) View.INVISIBLE else View.VISIBLE
        }
    }

    private companion object {
        const val MAX_TILES = 6
        const val ROW = 3
        const val UNIT_SP = 22f
        const val HOT_AIR_C = 40
    }
}

/** Tests antipollution : « Prêt » en vert, « En cours » en ambre ; carte cachée sans données. */
private class ReadinessCard(private val root: View) {
    private val context = root.context

    fun render(list: List<Readiness>) {
        val card = root.findViewById<View>(R.id.readinessCard)
        card.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
        val rows = root.findViewById<LinearLayout>(R.id.readinessRows)
        rows.removeAllViews()
        list.forEach { item ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                background = context.getDrawable(R.drawable.bg_m_rule_bottom)
            }
            row.addView(
                text(context.getString(item.monitor.label()), R.attr.veraFontBody, R.attr.veraText),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
            )
            row.addView(
                text(
                    context.getString(if (item.complete) R.string.engine_ready else R.string.engine_in_progress),
                    R.attr.veraFontStrong,
                    if (item.complete) R.attr.veraPositiveStrong else R.attr.veraWarning,
                ),
            )
            rows.addView(
                row,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(ROW_HEIGHT).toInt()),
            )
        }
    }

    private fun text(value: String, @AttrRes font: Int, @AttrRes color: Int) = TextView(context).apply {
        text = value
        textSize = ROW_SP
        typeface = context.themeFont(font)
        stateColor(color)
    }

    private companion object {
        const val ROW_SP = 16f
        const val ROW_HEIGHT = 40f
    }
}

/** Carte du code défaut : le premier code expliqué, ou « aucun code ». */
private class CodeCard(private val root: View, private val catalog: DtcCatalog) {
    private val context = root.context

    fun render(obd: ObdUiState) {
        val codes = obd.snapshot.codes.takeIf { obd.status == ObdStatus.CONNECTED }
        val first = codes?.firstOrNull()
        frame(alarm = first != null, count = codes.orEmpty().size, milOn = obd.snapshot.milOn)
        val dtc = first?.let(catalog::explain)
        val noCode = if (codes == null) R.string.engine_not_read else R.string.engine_no_code
        text(R.id.codeValue, first ?: context.getString(noCode))
        text(R.id.codeTitle, dtc?.description.orEmpty())
        root.findViewById<View>(R.id.codeTitle).visibility = if (dtc == null) View.GONE else View.VISIBLE
        text(R.id.codeAdvice, advice(dtc?.serious, codes, obd.pendingCodes))
        root.findViewById<View>(R.id.codeActions).visibility = if (first != null) View.VISIBLE else View.GONE
    }

    /** Cadre, compteur, voyant et icône : ambre et triangle s'il y a un code, sinon le bouclier. */
    private fun frame(alarm: Boolean, count: Int, milOn: Boolean) {
        root.findViewById<View>(R.id.codeCard).background = context.panel(
            context.themeColor(if (alarm) R.attr.veraHighlight else R.attr.veraPanel),
            context.themeDimension(R.attr.veraRadiusTile),
            context.themeColor(if (alarm) R.attr.veraAccent else R.attr.veraPanelStroke),
        )
        text(
            R.id.codeCount,
            if (alarm) {
                context.getString(
                    R.string.engine_code_count,
                    count,
                )
            } else {
                context.getString(R.string.engine_code_none)
            },
        )
        root.findViewById<TextView>(R.id.codeCount).setTextColor(
            context.themeColor(if (alarm) R.attr.veraAccentLight else R.attr.veraTextSecondary),
        )
        text(R.id.codeLight, context.getString(if (milOn) R.string.engine_light_on else R.string.engine_light_off))
        root.findViewById<ImageView>(R.id.codeIcon).apply {
            setImageResource(if (alarm) R.drawable.ic_m_alert else R.drawable.ic_m_shield)
            imageTintList =
                ColorStateList.valueOf(context.themeColor(if (alarm) R.attr.veraAccent else R.attr.veraPositiveStrong))
        }
    }

    private fun advice(serious: Boolean?, codes: List<String>?, pendingCodes: List<String>?): String {
        val pending = pendingCodes.orEmpty().filter { it !in codes.orEmpty() }
        return when {
            serious != null -> context.getString(if (serious) R.string.engine_serious else R.string.engine_not_urgent)
            codes == null -> context.getString(R.string.engine_not_read_detail)
            pending.isNotEmpty() -> context.getString(R.string.engine_pending, pending.joinToString())
            else -> context.getString(R.string.engine_no_code_detail)
        }
    }

    private fun text(id: Int, value: CharSequence) {
        root.findViewById<TextView>(id).text = value
    }
}

@StringRes
private fun Sensor.label(): Int = when (this) {
    Sensor.RPM -> R.string.sensor_rpm
    Sensor.COOLANT -> R.string.sensor_coolant
    Sensor.BATTERY -> R.string.sensor_battery
    Sensor.LOAD -> R.string.sensor_load
    Sensor.CONSUMPTION -> R.string.sensor_consumption
    Sensor.INTAKE -> R.string.sensor_intake
    Sensor.FUEL_LEVEL -> R.string.sensor_fuel
    Sensor.AMBIENT -> R.string.sensor_ambient
}

@DrawableRes
private fun Sensor.icon(): Int = when (this) {
    Sensor.RPM -> R.drawable.ic_m_gauge
    Sensor.COOLANT -> R.drawable.ic_m_thermometer
    Sensor.BATTERY -> R.drawable.ic_m_battery
    Sensor.LOAD -> R.drawable.ic_m_activity
    Sensor.CONSUMPTION, Sensor.FUEL_LEVEL -> R.drawable.ic_m_fuel
    Sensor.INTAKE -> R.drawable.ic_m_wind
    Sensor.AMBIENT -> R.drawable.ic_m_sun
}

@StringRes
private fun Readiness.Monitor.label(): Int = when (this) {
    Readiness.Monitor.CATALYST -> R.string.monitor_catalyst
    Readiness.Monitor.OXYGEN_SENSOR -> R.string.monitor_oxygen
    Readiness.Monitor.MISFIRE -> R.string.monitor_misfire
    Readiness.Monitor.EVAP -> R.string.monitor_evap
}

@StringRes
private fun rpmNote(rpm: Int) = when {
    rpm < IDLE_RPM -> R.string.note_idle
    rpm < HIGH_RPM -> R.string.note_normal
    else -> R.string.note_high_rpm
}

@AttrRes
private fun rpmColor(rpm: Int) = if (rpm < HIGH_RPM) R.attr.veraAccent else R.attr.veraWarning

@StringRes
private fun coolantNote(c: Int) = when {
    c < COLD_C -> R.string.note_cold
    c < HOT_C -> R.string.note_ideal
    else -> R.string.note_overheat
}

@AttrRes
private fun coolantColor(c: Int) = when {
    c < COLD_C -> R.attr.veraAccent
    c < HOT_C -> R.attr.veraPositiveStrong
    else -> R.attr.veraDanger
}

/** Batterie : 13,2 V au moins moteur tournant ; 12,4 V chargée, 12 V faible à l'arrêt (F24). */
private fun batteryState(volts: Double, running: Boolean): Pair<Int, Int> = when {
    running && volts >= RUNNING_OK_V -> R.string.note_alternator_ok to R.attr.veraPositiveStrong
    running -> R.string.note_low_charge to R.attr.veraWarning
    volts >= CHARGED_V -> R.string.note_battery_ok to R.attr.veraPositiveStrong
    volts >= LOW_V -> R.string.note_battery_watch to R.attr.veraWarning
    else -> R.string.note_battery_low to R.attr.veraDanger
}

@StringRes
private fun loadNote(percent: Int) = when {
    percent < SMOOTH_LOAD -> R.string.note_smooth
    percent < HIGH_LOAD -> R.string.note_medium_load
    else -> R.string.note_high_load
}

@AttrRes
private fun loadColor(percent: Int) = if (percent < HIGH_LOAD) R.attr.veraAccent else R.attr.veraWarning

private const val IDLE_RPM = 1_000
private const val HIGH_RPM = 3_500
private const val COLD_C = 70
private const val HOT_C = 105
private const val RUNNING_OK_V = 13.2
private const val CHARGED_V = 12.4
private const val LOW_V = 12.0
private const val SMOOTH_LOAD = 50
private const val HIGH_LOAD = 80
