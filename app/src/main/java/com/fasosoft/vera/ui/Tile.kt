package com.fasosoft.vera.ui

import android.widget.LinearLayout
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.fasosoft.vera.databinding.ItemTileBinding

/** Une grande tuile (v0.43) : icône, nom, état, et ce qu'elle ouvre. */
internal class Tile(@StringRes val title: Int, @DrawableRes val icon: Int, val value: String, val onClick: () -> Unit)

/** Remplit [container] de rangées de [columns] tuiles, de même hauteur, à toucher sans viser. */
internal fun VeraActivity.fillTiles(container: LinearLayout, tiles: List<Tile>, columns: Int) {
    container.removeAllViews()
    val gap = resources.displayMetrics.density * TILE_GAP_DP
    tiles.chunked(columns).forEachIndexed { rowIndex, row ->
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            isBaselineAligned = false
        }
        row.forEachIndexed { index, tile ->
            val item = ItemTileBinding.inflate(layoutInflater, line, false)
            item.icon.setImageResource(tile.icon)
            item.title.setText(tile.title)
            item.value.text = tile.value
            // v0.69 : à cinq par rangée (Réglages), le nom et l'état ont une ligne de plus
            if (columns >= WIDE_COLUMNS) {
                item.title.maxLines = WIDE_TITLE_LINES
                item.value.maxLines = WIDE_VALUE_LINES
            }
            item.root.contentDescription = "${getString(tile.title)}, ${tile.value}"
            item.root.setOnClickListener { tile.onClick() }
            Motion.pressable(item.root)
            (item.root.layoutParams as LinearLayout.LayoutParams).marginStart = if (index > 0) gap.toInt() else 0
            line.addView(item.root)
        }
        // Une dernière rangée incomplète garde des tuiles de même largeur
        repeat(columns - row.size) {
            line.addView(
                android.view.View(this),
                LinearLayout.LayoutParams(0, 0, 1f).apply { marginStart = gap.toInt() },
            )
        }
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        if (rowIndex > 0) params.topMargin = gap.toInt()
        container.addView(line, params)
    }
}

private const val TILE_GAP_DP = 16f
private const val WIDE_COLUMNS = 5
private const val WIDE_TITLE_LINES = 2
private const val WIDE_VALUE_LINES = 3
