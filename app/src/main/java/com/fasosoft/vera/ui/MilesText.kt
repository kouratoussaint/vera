package com.fasosoft.vera.ui

import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.widget.TextView
import com.fasosoft.vera.R
import kotlin.math.roundToInt

/**
 * v0.45 : kilométrage du compteur suivi de ses miles, plus petits et plus discrets :
 * « 148 320 km  92 162 mi ». Les miles gardent au moins 16 sp (v0.43).
 */
fun TextView.showKmWithMiles(kmText: String, km: Int) {
    val sp = textSize / resources.displayMetrics.scaledDensity
    val milesSp = (sp * MILES_RATIO).roundToInt().coerceAtLeast(MIN_SP)
    val text = SpannableStringBuilder(kmText).append(GAP)
    val start = text.length
    text.append(Formats.miles(km))
    text.setSpan(AbsoluteSizeSpan(milesSp, true), start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    text.setSpan(
        ForegroundColorSpan(context.themeColor(R.attr.veraTextSecondary)),
        start,
        text.length,
        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
    )
    setText(text, TextView.BufferType.SPANNABLE)
    contentDescription = "$kmText, ${Formats.miles(km).replace("mi", "miles")}"
}

private const val MILES_RATIO = 0.55f
private const val MIN_SP = 16
private const val GAP = "  "
