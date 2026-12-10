package com.fasosoft.vera.ui.home

import android.content.res.ColorStateList
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.annotation.DrawableRes
import androidx.annotation.IdRes
import androidx.core.graphics.ColorUtils
import com.fasosoft.vera.R
import com.fasosoft.vera.ui.Formats
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.panel
import com.fasosoft.vera.ui.stateColor
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.ui.themeFont

/* Accueil : relevés moteur (Carbone), tuiles (Harmattan) et durées restantes. */
internal fun HomeViews.stats(ui: HomeUi) {
    val column = root.findViewById<View>(R.id.homeStats) ?: return
    val r = ui.readings
    val rpm =
        stat(
            R.id.homeStatRpm,
            R.drawable.ic_m_gauge,
            R.string.home_stat_rpm,
            r?.rpm?.let(Formats::grouped),
            R.string.home_unit_rpm,
            r?.rpm?.let {
                it /
                    MAX_RPM
            },
            R.attr.veraText,
        )
    val coolant = r?.coolantC
    val hot = coolant != null && coolant >= HOT_ENGINE_C
    val cool =
        stat(
            R.id.homeStatCoolant,
            R.drawable.ic_m_thermometer,
            R.string.home_stat_engine,
            coolant?.toString(),
            R.string.home_unit_celsius,
            coolant?.let {
                (
                    it -
                        COOLANT_MIN
                    ) /
                    COOLANT_SPAN
            },
            if (hot) R.attr.veraDanger else R.attr.veraPositiveStrong,
        )
    val volts = r?.voltage
    val weak = volts != null && volts < WEAK_V
    val battery =
        stat(
            R.id.homeStatBattery,
            R.drawable.ic_m_battery,
            R.string.home_stat_battery,
            volts?.let(Formats::decimal),
            R.string.home_unit_volt,
            volts?.let {
                (
                    it -
                        VOLT_MIN
                    ) /
                    VOLT_SPAN
            },
            if (weak) R.attr.veraWarning else R.attr.veraPositiveStrong,
        )
    column.visibility = if (rpm || cool || battery) View.VISIBLE else View.GONE
}

@Suppress("LongParameterList")
internal fun HomeViews.stat(
    @IdRes id: Int,
    @DrawableRes icon: Int,
    label: Int,
    value: String?,
    unit: Int,
    fraction: Double?,
    @AttrRes color: Int,
): Boolean {
    val view = root.findViewById<View>(id)
    view?.visibility = if (value == null) View.GONE else View.VISIBLE
    if (view == null || value == null) return false
    view.findViewById<ImageView>(R.id.statIcon).setImageResource(icon)
    view.findViewById<TextView>(R.id.statLabel).setText(label)
    view.findViewById<TextView>(R.id.statValue).text = SpannableStringBuilder(value).append(" ")
        .append(
            context.getString(unit),
            SpanSet(
                context.themeFont(R.attr.veraFontNumbersRegular),
                context.dp(STAT_UNIT_SP).toInt(),
                context.themeColor(R.attr.veraTextSecondary),
            ),
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
    view.findViewById<View>(R.id.statBar).apply {
        setBackgroundColor(context.themeColor(color))
        (layoutParams as LinearLayout.LayoutParams).weight = ((fraction ?: 0.0).coerceIn(0.0, 1.0) * PERCENT).toFloat()
        requestLayout()
    }
    return true
}

@Suppress("LongParameterList")
internal fun HomeViews.tile(
    panel: View,
    @DrawableRes icon: Int,
    @AttrRes tint: Int,
    key: String,
    value: String,
    note: String?,
    @AttrRes soft: Int = tint,
) {
    val color = context.themeColor(tint)
    panel.findViewById<View>(R.id.tileBadge).background =
        context.panel(
            ColorUtils.setAlphaComponent(context.themeColor(soft), TILE_TINT_ALPHA),
            context.dp(TILE_BADGE_RADIUS),
        )
    panel.findViewById<ImageView>(R.id.tileIcon).apply {
        setImageResource(icon)
        imageTintList = ColorStateList.valueOf(color)
    }
    panel.findViewById<TextView>(R.id.tileKey).text = key
    panel.findViewById<TextView>(R.id.tileValue).text = value
    panel.findViewById<TextView>(R.id.tileNote).apply {
        text = note.orEmpty()
        visibility = if (note.isNullOrEmpty()) View.GONE else View.VISIBLE
        stateColor(tint)
    }
}

internal fun HomeViews.remaining(km: Int?, days: Long?): String = when {
    km != null && km > 0 -> context.getString(R.string.home_in_km, Formats.km(km))
    km != null -> context.getString(R.string.home_late_km, Formats.km(-km))
    days != null && days > 0 -> context.resources.getQuantityString(R.plurals.home_in_days, days.toInt(), days.toInt())
    days != null && days < 0 -> context.resources.getQuantityString(
        R.plurals.home_late_days,
        (-days).toInt(),
        (-days).toInt(),
    )
    else -> context.getString(R.string.home_today)
}

private const val HOT_ENGINE_C = 105
private const val WEAK_V = 12.0
private const val MAX_RPM = 6_000.0
private const val COOLANT_MIN = 40.0
private const val COOLANT_SPAN = 80.0
private const val VOLT_MIN = 10.0
private const val VOLT_SPAN = 5.0
private const val PERCENT = 100.0
private const val STAT_UNIT_SP = 22f
private const val TILE_BADGE_RADIUS = 16f
private const val TILE_TINT_ALPHA = 38
