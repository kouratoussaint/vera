package com.fasosoft.vera.mobile.ui

import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import com.fasosoft.vera.mobile.databinding.ItemFoldBinding

/** Ce qu'affiche une partie repliable : clé gardée, profondeur (0 : en haut), titre, détail, valeur à droite. */
internal class FoldRow(val key: String, val level: Int, val title: String, val detail: String, val value: String)

/**
 * Dev Vera Mobile, Vera Mobile 0.14 (planche MobileTrajetsReplis) : parties qu'on replie d'un
 * toucher, la flèche tournée vers le bas (fermée) ou le haut (ouverte). Le contenu d'une partie
 * n'est créé qu'à sa première ouverture, pour rester fluide avec des milliers de trajets. Les clés
 * ouvertes sont rendues à [changed] à chaque toucher.
 */
internal class Fold(
    private val inflater: LayoutInflater,
    opened: Set<String>,
    private val changed: (Set<String>) -> Unit,
) {
    private val open = opened.toMutableSet()

    fun add(parent: LinearLayout, row: FoldRow, fill: (LinearLayout) -> Unit): ItemFoldBinding {
        val b = ItemFoldBinding.inflate(inflater, parent, true)
        val density = parent.resources.displayMetrics.density
        b.foldHead.setPaddingRelative((row.level * INDENT_DP * density).toInt(), 0, 0, 0)
        b.foldTitle.text = row.title
        b.foldDetail.text = row.detail
        b.foldValue.text = row.value
        if (row.level > 0) b.foldTitle.textSize = SMALL_SP
        show(b, row.key in open, fill)
        b.foldHead.setOnClickListener {
            val now = row.key !in open
            if (now) open += row.key else open -= row.key
            show(b, now, fill)
            changed(open.toSet())
        }
        return b
    }

    private fun show(b: ItemFoldBinding, opened: Boolean, fill: (LinearLayout) -> Unit) {
        if (opened && b.foldBody.childCount == 0) fill(b.foldBody)
        b.foldBody.visibility = if (opened) View.VISIBLE else View.GONE
        b.foldChevron.rotation = if (opened) UP else DOWN
        b.foldHead.isActivated = opened
        b.foldHead.contentDescription = "${b.foldTitle.text}, ${b.foldDetail.text}, ${b.foldValue.text}"
    }

    private companion object {
        const val INDENT_DP = 12
        const val SMALL_SP = 15f
        const val UP = -90f
        const val DOWN = 90f
    }
}
