package com.fasosoft.vera.launcher

import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.annotation.IdRes
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.launcher.SideBlock
import com.fasosoft.vera.service.GpsStatus
import com.fasosoft.vera.service.ObdStatus
import com.fasosoft.vera.ui.Formats
import com.fasosoft.vera.ui.home.HomeViews
import com.fasosoft.vera.ui.stateColor
import com.fasosoft.vera.ui.themeColor
import java.time.format.DateTimeFormatter
import java.util.Locale

/* Lanceur : en-tête, état, ligne de vitesse, message de Carbone et bloc de droite. */

/** Heure, date et température extérieure (cachée sans OBD 01 46). */
internal fun HomeViews.header(ui: LauncherUi) {
    val home = ui.home
    val time = home.now.format(TIME)
    val ambient = home.readings?.ambientC
    val date = root.findViewById<TextView>(R.id.launcherDate)
    if (date != null) {
        text(R.id.launcherTime, time)
        val words = greetings.dateWords(home.today).let { words ->
            if (date.tagValue("capitalize") != null) words.replaceFirstChar { it.titlecase(Locale.FRENCH) } else words
        }
        date.text = ambient?.let { context.getString(R.string.launcher_date_temp, words, it) } ?: words
        return
    }
    // Carbone : « 16:51 · MER. 9 DÉC. · 31 °C », les points en gris
    val muted = context.themeColor(R.attr.veraTextMuted)
    val parts = listOfNotNull(time, home.now.format(SHORT_DATE).uppercase(Locale.FRENCH), ambient?.let { "$it °C" })
    val line = SpannableStringBuilder()
    parts.forEachIndexed { index, part ->
        if (index > 0) {
            line.append(" ").append("·", ForegroundColorSpan(muted), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE).append(" ")
        }
        line.append(part)
    }
    text(R.id.launcherTime, line)
}

/** Téléphone relié, GPS et OBD : seulement ce qui fonctionne. */
internal fun HomeViews.status(ui: LauncherUi) {
    statusItem(R.id.launcherStatusPhone, ui.phone, R.attr.veraAccent, null)
    statusItem(R.id.launcherStatusGps, ui.home.gps == GpsStatus.OK, R.attr.veraPositive, R.attr.veraPositive)
    statusItem(
        R.id.launcherStatusObd,
        ui.home.obd.status == ObdStatus.CONNECTED,
        R.attr.veraAccent,
        R.attr.veraAccent,
    )
}

private fun HomeViews.statusItem(@IdRes id: Int, visible: Boolean, @AttrRes icon: Int, @AttrRes text: Int?) {
    val view = root.findViewById<TextView>(id) ?: return
    view.visibility = if (visible) View.VISIBLE else View.GONE
    if (view.compoundDrawablesRelative[0] != null) {
        view.startIcon(STATUS_ICON_DP, context.themeColor(icon))
    } else {
        text?.let { view.setTextColor(context.themeColor(it)) }
    }
}

/** « km/h · Route 90 » sous la vitesse. */
internal fun HomeViews.speedLine(ui: LauncherUi) {
    val profile = ui.home.settings.activeProfile
    text(R.id.launcherSpeedLine, context.getString(R.string.launcher_speed_line, profile.name, ui.home.limitKmh))
}

/** Carbone : salutation et message de Vera sur une ligne. */
internal fun HomeViews.veraLine() {
    val line = root.findViewById<TextView>(R.id.launcherVeraLine) ?: return
    val greeting = root.findViewById<TextView>(R.id.homeGreeting)?.text?.toString().orEmpty()
    val message = root.findViewById<TextView>(R.id.homeMessage)?.text?.toString().orEmpty()
    line.text = listOf(greeting, message).filter { it.isNotBlank() }.joinToString(" ")
}

/**
 * Bloc de droite : navigation et bloc Voiture (Aurore, Harmattan), régime et bloc Voiture
 * (Carbone). v0.49 : les lignes du bloc Voiture viennent de [com.fasosoft.vera.ui.home.CarBoard].
 */
internal fun HomeViews.side(ui: LauncherUi) {
    val side = ui.config.side
    val vehicle = side == SideBlock.BOTH || side == SideBlock.VEHICLE
    show(R.id.launcherNav, side == SideBlock.BOTH || side == SideBlock.NAVIGATION)
    show(R.id.launcherVehicle, vehicle)
    rpm(ui, vehicle)
    carLines(ui.home, vehicle)
    carAlert(ui.home)
    tripLine(ui.home)
    lagon(ui.home)
    val container = root.findViewById<ViewGroup>(R.id.launcherSide) ?: return
    val any = (0 until container.childCount).any { container.getChildAt(it).visibility == View.VISIBLE }
    container.visibility = if (any) View.VISIBLE else View.GONE
}

/** Carbone : le régime reste en tête de colonne ; une ligne sans donnée disparaît. */
private fun HomeViews.rpm(ui: LauncherUi, visible: Boolean) {
    if (root.findViewById<View>(R.id.launcherLiveRpm) == null) return
    val readings = ui.home.readings?.takeIf { visible }
    liveRow(
        R.id.launcherLiveRpm,
        R.id.launcherLiveRpmValue,
        readings?.rpm?.let {
            context.getString(R.string.launcher_live_rpm_value, Formats.grouped(it))
        },
        R.attr.veraText,
    )
}

private fun HomeViews.liveRow(@IdRes row: Int, @IdRes value: Int, text: String?, @AttrRes color: Int) {
    show(row, text != null)
    root.findViewById<TextView>(value)?.apply {
        this.text = text.orEmpty()
        stateColor(color)
    }
}

private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val SHORT_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH)
private const val STATUS_ICON_DP = 24f
