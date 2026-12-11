package com.fasosoft.vera.launcher

import android.app.Activity
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StringRes
import com.fasosoft.vera.R
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.VeraTheme
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.expandTouch
import com.fasosoft.vera.ui.panel
import com.fasosoft.vera.ui.style
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.ui.views.ToggleView

/* Personnaliser l'accueil : vignettes de thème et lignes à interrupteur (maquette LanceurReglages). */

/**
 * Vignettes de thème, deux par ligne depuis Lagon (v0.50 : quatre thèmes, noms en entier) ;
 * un choix redessine tout de suite l'écran.
 */
internal fun Activity.themeCards(container: LinearLayout, current: VeraTheme) {
    container.orientation = LinearLayout.VERTICAL
    VeraTheme.entries.chunked(THEMES_PER_ROW).forEachIndexed { rowIndex, themes ->
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        container.addView(
            row,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                if (rowIndex > 0) topMargin = dp(CARD_GAP).toInt()
            },
        )
        themes.forEachIndexed { index, theme -> row.addView(themeCard(theme, current), cardParams(index)) }
    }
}

private fun Activity.cardParams(index: Int) =
    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
        if (index > 0) marginStart = dp(CARD_GAP).toInt()
    }

private fun Activity.themeCard(theme: VeraTheme, current: VeraTheme): View {
    val card = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val padding = dp(CARD_PADDING).toInt()
        setPadding(padding, padding, padding, padding)
        background = panel(
            getColor(theme.preview.background),
            dp(CARD_RADIUS),
            if (theme == current) getColor(theme.preview.accent) else themeColor(R.attr.veraPanelStroke),
            strokeDp = 2f,
        )
        contentDescription = getString(theme.label)
        setOnClickListener { VeraState.updateTheme(theme) }
    }
    card.addView(
        ImageView(this).apply { background = panel(getColor(theme.preview.accent), dp(DOT / 2)) },
        LinearLayout.LayoutParams(dp(DOT).toInt(), dp(DOT).toInt()),
    )
    card.addView(View(this), LinearLayout.LayoutParams(0, 0, 1f))
    card.addView(
        TextView(this).apply {
            text = getString(theme.label)
            style(THEME_SP, R.attr.veraFontStrong)
            setTextColor(getColor(theme.preview.text))
        },
    )
    return card
}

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
private const val CARD_RADIUS = 18f
private const val CARD_GAP = 10f
private const val DOT = 30f
private const val THEME_SP = 16f
private const val THEMES_PER_ROW = 2
private const val TOGGLE_ROW = 64f
private const val TOGGLE_SP = 16f
private const val TOGGLE_LINE = 1.1f
private const val TOGGLE_W = 64f
private const val TOGGLE_H = 36f
