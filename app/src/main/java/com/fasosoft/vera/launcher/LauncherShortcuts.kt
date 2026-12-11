package com.fasosoft.vera.launcher

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.launcher.LauncherConfig
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.home.HomeViews
import com.fasosoft.vera.ui.panel
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.ui.themeResource

/* Lanceur : les huit raccourcis, dessinés par la mise en page de raccourci du thème. */

/**
 * « Toutes les applis » (le huitième) est dessiné en premier, à gauche, dans tous les thèmes
 * (v0.21) ; [index] reste celui du raccourci, pour le toucher et pour le réglage. v0.50 : avec
 * plusieurs [containers] (Lagon), les raccourcis sont répartis à parts égales, dans l'ordre.
 */
internal fun HomeViews.shortcutViews(
    containers: List<LinearLayout>,
    buttons: List<ShortcutButton>,
    actions: LauncherActions,
) {
    containers.forEach { it.removeAllViews() }
    val inflater = LayoutInflater.from(context)
    val layout = context.themeResource(R.attr.veraShortcutLayout)
    val order = listOf(buttons.lastIndex) + (0 until buttons.lastIndex)
    val perContainer = (order.size + containers.size - 1) / containers.size
    order.forEachIndexed { position, index ->
        val container = containers[position / perContainer]
        val button = buttons[index]
        val item = inflater.inflate(layout, container, false)
        if (position % perContainer > 0) gap(item, container)
        if (item.tagValue("divider") != null && position < buttons.lastIndex) {
            item.background = context.getDrawable(R.drawable.bg_l_rule_end)
        }
        fill(item, button)
        item.setOnClickListener { actions.shortcut(index) }
        if (index < LauncherConfig.SETTABLE) {
            item.setOnLongClickListener {
                actions.pickShortcut(index)
                true
            }
        }
        container.addView(item)
    }
}

/** Écart de la maquette (« gap:10 ») : à gauche dans une ligne, au-dessus dans une colonne. */
private fun HomeViews.gap(item: View, container: LinearLayout) {
    val space = context.dp(item.tagValue("gap")?.toFloatOrNull() ?: 0f).toInt()
    val params = item.layoutParams as LinearLayout.LayoutParams
    if (container.orientation == LinearLayout.VERTICAL) params.topMargin = space else params.marginStart = space
}

private fun HomeViews.fill(item: View, button: ShortcutButton) {
    val icons = listOf(
        R.attr.veraShortcutAllIcon,
        R.attr.veraShortcutIcon1,
        R.attr.veraShortcutIcon2,
        R.attr.veraShortcutIcon3,
        R.attr.veraShortcutIcon4,
    )
    val tints = listOf(
        R.attr.veraShortcutAllTint,
        R.attr.veraShortcutTint1,
        R.attr.veraShortcutTint2,
        R.attr.veraShortcutTint3,
        R.attr.veraShortcutTint4,
    )
    val tile = item.findViewById<View>(R.id.shortcutTile)
    tile.tagValue("radius")?.toFloatOrNull()?.let { radius ->
        tile.background = context.panel(
            context.themeColor(tints[button.group]),
            context.dp(radius),
            context.themeColor(R.attr.veraPanelStroke),
        )
    }
    item.findViewById<ImageView>(R.id.shortcutIcon).apply {
        if (button.appIcon != null) {
            setImageDrawable(button.appIcon)
            imageTintList = null
            // v0.18 : l'icône d'une appli inconnue tient dans une pastille neutre, comme les icônes au trait
            val size = layoutParams?.width?.takeIf { it > 0 } ?: context.dp(PASTILLE_FALLBACK).toInt()
            background = context.panel(context.themeColor(R.attr.veraChip), size / 2f)
            val inset = (size * PASTILLE_INSET).toInt()
            setPadding(inset, inset, inset, inset)
        } else {
            setImageResource(button.icon)
            imageTintList = ColorStateList.valueOf(context.themeColor(icons[button.group]))
            background = null
            setPadding(0, 0, 0, 0)
        }
        alpha = if (button.missing) MISSING_ALPHA else 1f
    }
    val label = if (item.tagValue("short") != null) button.shortLabel else button.label
    item.findViewById<TextView>(R.id.shortcutLabel).text = label
    item.contentDescription = label
}

private const val MISSING_ALPHA = 0.45f

private const val PASTILLE_INSET = 0.16f
private const val PASTILLE_FALLBACK = 40f
