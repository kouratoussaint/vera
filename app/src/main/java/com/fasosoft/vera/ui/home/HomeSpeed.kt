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

/* Accueil : vitesse, limite, compteur, anneau et profils. */
internal fun HomeViews.speed(ui: HomeUi) {
    val speed = ui.speedKmh
    val profile = ui.settings.activeProfile
    val color = when {
        ui.alerting -> R.attr.veraDanger
        speed != null && speed > ui.limitKmh -> R.attr.veraWarning
        else -> R.attr.veraText
    }
    root.findViewById<TextView>(R.id.homeSpeed)?.apply {
        text = speed?.toString() ?: context.getString(R.string.speed_no_value)
        setTextColor(context.themeColor(color))
    }
    text(R.id.homeLimit, ui.limitKmh.toString())
    text(R.id.homeProfile, context.getString(R.string.home_profile, profile.name))
    text(R.id.homeAlertAt, context.getString(R.string.home_alert_at, ui.alertKmh))
    text(R.id.homeProfileTag, "${profile.name} ${ui.limitKmh}")
    root.findViewById<TextView>(R.id.homeLimitLine)?.text = limitLine(ui)
    root.findViewById<GaugeView>(R.id.homeGauge)?.setValues(speed, ui.limitKmh, ui.alerting)
    root.findViewById<SpeedRingView>(R.id.homeRing)?.alerting = ui.alerting
    root.findViewById<LinearLayout>(R.id.homeProfiles)?.let { profiles(it, ui.settings) }
}

internal fun HomeViews.limitLine(ui: HomeUi): CharSequence {
    val text = context.getString(R.string.home_limit_line, ui.limitKmh, ui.alertKmh)
    val number = ui.limitKmh.toString()
    val start = text.indexOf(number)
    return SpannableStringBuilder(text).apply {
        setSpan(ForegroundColorSpan(context.themeColor(R.attr.veraDanger)), start, start + number.length, 0)
        setSpan(TypefaceSpan(context.themeFont(R.attr.veraFontStrong)), start, start + number.length, 0)
    }
}

internal fun HomeViews.profiles(container: LinearLayout, settings: SpeedSettings) {
    container.removeAllViews()
    settings.profiles.forEachIndexed { index, profile ->
        val active = profile.id == settings.activeProfileId
        val fill = context.themeColor(if (active) R.attr.veraAccent2 else R.attr.veraBackground)
        val stroke = context.themeColor(if (active) R.attr.veraAccent2 else R.attr.veraPanelStroke)
        val fg = context.themeColor(if (active) R.attr.veraOnNavActive else R.attr.veraTextSoft)
        val label = SpannableStringBuilder(profile.name).append("\n")
            .append(
                profile.limitKmh.toString(),
                SpanSet(context.themeFont(R.attr.veraFontNumbersRegular), context.dp(PROFILE_LIMIT_SP).toInt()),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        val button = TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            typeface = context.themeFont(R.attr.veraFontStrong)
            textSize = PROFILE_NAME_SP
            setTextColor(fg)
            setLineSpacing(0f, PROFILE_LINE)
            background = context.panel(fill, context.dp(PROFILE_RADIUS), stroke, touchable = true)
            contentDescription = context.getString(R.string.home_profile, profile.name)
            setOnClickListener { VeraState.updateSpeedSettings { it.withActiveProfile(profile.id) } }
        }
        val params = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        if (index > 0) params.marginStart = context.dp(PROFILE_GAP).toInt()
        container.addView(button, params)
    }
}


private const val PROFILE_NAME_SP = 15f
private const val PROFILE_LIMIT_SP = 20f
private const val PROFILE_LINE = 1.2f
private const val PROFILE_RADIUS = 18f
private const val PROFILE_GAP = 8f
