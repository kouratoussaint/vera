package com.fasosoft.vera.launcher

import android.app.Activity
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StringRes
import com.fasosoft.vera.R
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.expandTouch
import com.fasosoft.vera.ui.style
import com.fasosoft.vera.ui.views.ToggleView

/* Personnaliser l'accueil : lignes à interrupteur (maquette LanceurReglages). */

/** Ligne de 64 dp au moins : texte et interrupteur ; toute la ligne bascule l'interrupteur. */
internal fun Activity.toggleRow(
    container: LinearLayout,
    @StringRes label: Int,
    on: Boolean,
    change: (Boolean) -> Unit,
): ToggleView {
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(TOGGLE_ROW).toInt()
        background = getDrawable(R.drawable.bg_m_rule_bottom)
    }
    row.addView(
        TextView(this).apply {
            text = getString(label)
            style(TOGGLE_SP, R.attr.veraFontBody)
            setLineSpacing(0f, TOGGLE_LINE)
        },
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
    )
    val toggle = ToggleView(this).apply {
        isChecked = on
        contentDescription = getString(label)
        onChange = change
    }
    row.addView(
        toggle,
        LinearLayout.LayoutParams(dp(TOGGLE_W).toInt(), dp(TOGGLE_H).toInt()).apply {
            marginStart =
                dp(CARD_PADDING).toInt()
        },
    )
    toggle.expandTouch()
    row.setOnClickListener { toggle.performClick() }
    container.addView(row)
    return toggle
}

private const val CARD_PADDING = 12f
private const val TOGGLE_ROW = 64f
private const val TOGGLE_SP = 16f
private const val TOGGLE_LINE = 1.1f
private const val TOGGLE_W = 64f
private const val TOGGLE_H = 36f
