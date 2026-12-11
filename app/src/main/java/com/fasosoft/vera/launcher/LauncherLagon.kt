package com.fasosoft.vera.launcher

import android.view.View
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.annotation.DrawableRes
import androidx.annotation.IdRes
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.followup.Urgency
import com.fasosoft.vera.ui.Formats
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.home.CarBoard
import com.fasosoft.vera.ui.home.CarItem
import com.fasosoft.vera.ui.home.CarLevel
import com.fasosoft.vera.ui.home.HomeUi
import com.fasosoft.vera.ui.home.HomeViews
import com.fasosoft.vera.ui.home.carValue
import com.fasosoft.vera.ui.home.remainingText
import com.fasosoft.vera.ui.stateColor
import com.fasosoft.vera.ui.views.SpeedDial

/*
 * v0.50 : cadran du thème Lagon (ADR 0031) — voiture animée, quatre mesures, codes et échéance.
 * v0.51 : vitesse des cadrans des autres thèmes et mesures de Course.
 */

/**
 * Vitesse du cadran ou de la route (animation), quatre mesures et ligne d'état sous la voiture
 * (Lagon), aussi les mesures de Course (v0.51) ; une vue absente est ignorée.
 */
internal fun HomeViews.lagon(home: HomeUi) {
    (root.findViewById<View>(R.id.launcherDial) as? SpeedDial)?.speedKmh = home.speedKmh ?: 0
    engine(home)
    fuelAndService(home)
    status(home)
}

/** Température du moteur et tension de la batterie (rouges au-delà des seuils du bloc Voiture). */
private fun HomeViews.engine(home: HomeUi) {
    val readings = home.readings
    val coolant = readings?.coolantC
    reading(
        R.id.lagonEngine,
        R.drawable.ic_m_thermometer,
        context.getString(R.string.car_key_engine),
        coolant?.let { context.getString(R.string.car_value_temp, it) },
        if ((coolant ?: 0) >= CarBoard.HOT_C) R.attr.veraDanger else R.attr.veraPositive,
    )
    val volts = readings?.voltage
    val weak = volts != null && (readings.rpm ?: 0) > 0 && volts < CarBoard.WEAK_VOLTS
    reading(
        R.id.lagonBattery,
        R.drawable.ic_m_battery,
        context.getString(R.string.car_key_battery),
        volts?.let { context.getString(R.string.car_value_volts, Formats.decimal(it)) },
        if (weak) R.attr.veraDanger else R.attr.veraPositive,
    )
}

/** Carburant (niveau et autonomie, sinon consommation) et prochain entretien. */
private fun HomeViews.fuelAndService(home: HomeUi) {
    val fuel = CarBoard.items(home, ALL).firstOrNull { it is CarItem.Fuel }
    reading(
        R.id.lagonFuel,
        R.drawable.ic_m_fuel,
        context.getString(R.string.car_key_fuel),
        fuel?.let { context.carValue(it) },
        if (fuel?.level == CarLevel.WATCH) R.attr.veraWarning else R.attr.veraText,
    )
    val task = home.maintenance
    reading(
        R.id.lagonService,
        R.drawable.ic_m_wrench,
        task?.task?.name ?: context.getString(R.string.car_key_service),
        task?.let { context.remainingText(it.remainingKm, it.remainingDays) },
        if (task?.urgency == Urgency.DUE) R.attr.veraDanger else R.attr.veraWarning,
    )
}

/** « AUCUN CODE DÉFAUT » ou le code, puis la prochaine échéance (« Assurance dans 23 jours »). */
private fun HomeViews.status(home: HomeUi) {
    val line = root.findViewById<TextView>(R.id.launcherCarStatus) ?: return
    val codes = home.obd.snapshot.codes.orEmpty().takeIf { home.obdConnected }
    line.text = when {
        codes == null -> context.getString(R.string.car_engine_off)
        codes.isEmpty() -> context.getString(R.string.car_status_ok)
        else -> context.getString(R.string.car_status_codes, codes.joinToString(" · "))
    }
    line.stateColor(if (codes.isNullOrEmpty()) R.attr.veraText else R.attr.veraDanger)
    val deadline = home.deadline
    val days = deadline?.remainingDays
    text(
        R.id.launcherCarStatusDetail,
        if (deadline != null && days != null) {
            context.getString(R.string.car_banner_deadline, deadline.deadline.name, context.remainingText(null, days))
        } else {
            ""
        },
    )
}

private fun HomeViews.reading(
    @IdRes id: Int,
    @DrawableRes icon: Int,
    label: String,
    value: String?,
    @AttrRes color: Int,
) {
    val item = root.findViewById<View>(id) ?: return
    item.findViewById<TextView>(R.id.lagonKey).apply {
        text = label
        val size = context.dp(KEY_ICON_DP).toInt()
        setCompoundDrawablesRelative(context.getDrawable(icon)?.apply { setBounds(0, 0, size, size) }, null, null, null)
    }
    item.findViewById<TextView>(R.id.lagonValue).apply {
        text = value ?: context.getString(R.string.lagon_no_value)
        stateColor(if (value == null) R.attr.veraTextSecondary else color)
    }
}

private const val ALL = 6
private const val KEY_ICON_DP = 18f
