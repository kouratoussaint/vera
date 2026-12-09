package com.fasosoft.vera.ui.home

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.TypefaceSpan
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.annotation.DrawableRes
import androidx.annotation.IdRes
import androidx.core.graphics.ColorUtils
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.followup.Urgency
import com.fasosoft.vera.feature.speed.SpeedSettings
import com.fasosoft.vera.service.GpsStatus
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.Formats
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.panel
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.ui.themeFont
import com.fasosoft.vera.ui.views.GaugeView
import com.fasosoft.vera.ui.views.SpeedRingView

/* Accueil : puces d'état, trajet, carburant, entretien, échéance et moteur. */
internal fun HomeViews.chips(ui: HomeUi) {
    val readings = ui.readings
    show(R.id.homeChipObd, ui.obdConnected)
    show(R.id.homeChipGps, ui.gps == GpsStatus.OK)
    val coolant = readings?.coolantC
    show(R.id.homeChipEngine, coolant != null)
    coolant?.let { text(R.id.homeChipEngineText, context.getString(R.string.home_chip_engine, it)) }
    val outside = readings?.ambientC
    show(R.id.homeChipOutside, outside != null)
    outside?.let { text(R.id.homeChipOutsideText, context.getString(R.string.home_chip_outside, it)) }
}

internal fun HomeViews.trip(ui: HomeUi) {
    val trip = ui.trip
    show(R.id.homeTripPanel, trip != null)
    trip ?: return
    val km = Formats.decimal(trip.km)
    text(R.id.homeTripValue, context.getString(R.string.home_trip_value, trip.minutes, km))
    text(R.id.homeTripKm, context.getString(R.string.home_trip_km, km))
    val l100 = trip.liters?.takeIf { trip.km >= MIN_TRIP_KM }?.let { it / trip.km * HUNDRED }
    text(
        R.id.homeTripDetail,
        l100?.let { context.getString(R.string.home_trip_detail_l100, trip.minutes, Formats.decimal(it)) }
            ?: context.getString(R.string.home_trip_detail, trip.minutes),
    )
}

internal fun HomeViews.fuel(ui: HomeUi) {
    val percent = ui.readings?.fuelLevelPercent
    val range = ui.rangeKm
    val average = ui.averageL100
    val days = HomeFacts.daysSinceFill(ui.followUp, ui.today)
    val lastFill = days?.let {
        if (it == 0L) context.getString(R.string.home_fuel_today) else context.getString(R.string.home_fuel_last, it.toInt())
    }
    val value = percent?.let { context.getString(R.string.home_fuel_percent, it) }
        ?: average?.let { context.getString(R.string.home_fuel_average, Formats.decimal(it)) }
    show(R.id.homeFuelPanel, value != null)
    value ?: return
    val rangeText = range?.let { context.getString(R.string.home_fuel_range, Formats.km(it)) }
    val panel = root.findViewById<View>(R.id.homeFuelPanel)
    if (panel.findViewById<View>(R.id.tileKey) != null) {
        // Tuile Harmattan : « 62 % · 410 km » puis la date du dernier plein
        val combined = listOfNotNull(value, range?.let(Formats::km)).joinToString(" · ")
        tile(panel, R.drawable.ic_m_fuel, R.attr.veraAccent2, context.getString(R.string.home_fuel), combined, lastFill)
        return
    }
    text(R.id.homeFuelValue, value)
    text(R.id.homeFuelDetail, rangeText ?: lastFill.orEmpty())
    show(R.id.homeFuelTrack, percent != null)
    root.findViewById<View>(R.id.homeFuelBar)?.let { bar ->
        (bar.layoutParams as LinearLayout.LayoutParams).weight = (percent ?: 0).toFloat()
        bar.requestLayout()
    }
}

internal fun HomeViews.maintenance(ui: HomeUi) {
    val status = ui.maintenance
    show(R.id.homeMaintenancePanel, status != null)
    status ?: return
    val detail = remaining(status.remainingKm, status.remainingDays)
    val color = if (status.urgency == Urgency.DUE) R.attr.veraDanger else R.attr.veraWarning
    val panel = root.findViewById<View>(R.id.homeMaintenancePanel)
    if (panel.findViewById<View>(R.id.tileKey) != null) {
        tile(panel, R.drawable.ic_m_wrench, R.attr.veraAccent2, status.task.name, detail, context.getString(R.string.home_reminder_at))
        return
    }
    text(R.id.homeMaintenanceName, status.task.name)
    root.findViewById<TextView>(R.id.homeMaintenanceDetail)?.apply {
        text = detail
        setTextColor(context.themeColor(color))
    }
}

internal fun HomeViews.deadline(ui: HomeUi) {
    val status = ui.deadline
    val panel = root.findViewById<View>(R.id.homeDeadlinePanel) ?: return
    panel.visibility = if (status == null) View.GONE else View.VISIBLE
    val due = status?.deadline?.dueDate ?: return
    tile(
        panel,
        R.drawable.ic_m_calendar,
        R.attr.veraAccentLight,
        status.deadline.name,
        remaining(null, status.remainingDays),
        context.getString(R.string.home_deadline_on, greetings.dateWords(due).substringAfter(' ')),
        soft = R.attr.veraAccent,
    )
}

internal fun HomeViews.engine(ui: HomeUi) {
    val readings = ui.readings
    show(R.id.homeEnginePanel, readings != null)
    readings ?: return
    val codes = ui.obd.snapshot.codes.orEmpty()
    val volts = readings.voltage?.let(Formats::decimal)
    val panel = root.findViewById<View>(R.id.homeEnginePanel)
    val ok = codes.isEmpty() && !ui.obd.snapshot.milOn
    if (panel.findViewById<View>(R.id.tileKey) != null) {
        val short = listOfNotNull(readings.coolantC?.let { "$it °C" }, volts?.let { "$it V" }).joinToString(" · ")
        tile(
            panel,
            R.drawable.ic_m_shield,
            if (ok) R.attr.veraPositive else R.attr.veraWarning,
            context.getString(R.string.home_engine),
            context.getString(if (ok) R.string.home_engine_ok else R.string.home_engine_watch),
            short,
            soft = if (ok) R.attr.veraPositiveStrong else R.attr.veraWarning,
        )
        return
    }
    text(
        R.id.homeEngineTitle,
        if (codes.isEmpty()) {
            context.getString(R.string.home_no_code)
        } else {
            context.resources.getQuantityString(R.plurals.home_codes, codes.size, codes.size)
        },
    )
    val detail = listOfNotNull(
        readings.coolantC?.let { "$it °C" },
        volts?.let { context.getString(R.string.home_battery, it) },
    ).joinToString(" · ")
    text(R.id.homeEngineDetail, detail)
}


private const val MIN_TRIP_KM = 0.5
private const val HUNDRED = 100.0
