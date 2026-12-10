package com.fasosoft.vera.trips

import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.followup.TripSort
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.ui.themeFont

private val SORTS = listOf(
    TripSort.RECENT to R.string.trips_sort_recent,
    TripSort.OLDEST to R.string.trips_sort_oldest,
    TripSort.DISTANCE to R.string.trips_sort_distance,
    TripSort.DURATION to R.string.trips_sort_duration,
    TripSort.COST to R.string.trips_sort_cost,
)

private const val CHIP_HEIGHT = 48f
private const val CHIP_PADDING = 18f
private const val CHIP_GAP = 10f
private const val CHIP_SP = 16f

/** Puces de tri du carnet et option « Regrouper les arrêts courts » (v0.29). */
internal fun sorts(row: LinearLayout, sort: TripSort, merge: Boolean, changed: (TripSort, Boolean) -> Unit) {
    row.removeAllViews()
    SORTS.forEach { (value, label) -> row.addView(chip(row, label, value == sort) { changed(value, merge) }) }
    row.addView(chip(row, R.string.trips_merge, merge) { changed(sort, !merge) })
}

private fun chip(row: LinearLayout, label: Int, on: Boolean, click: () -> Unit): TextView {
    val context = row.context
    return TextView(context).apply {
        setText(label)
        gravity = Gravity.CENTER
        textSize = CHIP_SP
        typeface = context.themeFont(R.attr.veraFontMedium)
        val pad = context.dp(CHIP_PADDING).toInt()
        setPadding(pad, 0, pad, 0)
        setTextColor(context.themeColor(if (on) R.attr.veraOnAccent else R.attr.veraTextSoft))
        background = context.getDrawable(if (on) R.drawable.bg_l_filter_on else R.drawable.bg_l_filter)
        isSelected = on
        setOnClickListener { click() }
        layoutParams =
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, context.dp(CHIP_HEIGHT).toInt())
                .apply { if (row.childCount > 0) marginStart = context.dp(CHIP_GAP).toInt() }
    }
}
