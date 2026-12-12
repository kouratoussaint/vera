package com.fasosoft.vera.launcher

import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.launcher.FreeBlock

/**
 * Barre du mode édition de l'accueil libre (v0.57) : consigne, blocs masqués à remettre, grille,
 * annuler la dernière modification (v0.61), réinitialiser, terminer. Elle prend la place de
 * l'en-tête pendant l'édition.
 */
internal class FreeLayoutToolbar(private val root: View, private val editor: FreeLayoutEditor) {
    private val bar = root.findViewById<View>(R.id.synapseToolbar)
    private val header = root.findViewById<View>(R.id.synapseHeader)
    private val hintView = root.findViewById<TextView>(R.id.synapseHint)
    private val chips = root.findViewById<LinearLayout>(R.id.synapseHidden)
    private val gridButton = root.findViewById<TextView>(R.id.synapseGrid)

    var grid = true
        private set

    init {
        gridButton?.setOnClickListener {
            grid = !grid
            gridButton.setText(if (grid) R.string.free_grid_on else R.string.free_grid_off)
            editor.grid(grid)
        }
        root.findViewById<View>(R.id.synapseUndo)?.setOnClickListener { editor.undo() }
        root.findViewById<View>(R.id.synapseReset)?.setOnClickListener { editor.reset() }
        root.findViewById<View>(R.id.synapseDone)?.setOnClickListener { editor.stop() }
    }

    fun show(editing: Boolean, blocks: List<FreeBlock>) {
        bar?.visibility = if (editing) View.VISIBLE else View.GONE
        header?.visibility = if (editing) View.INVISIBLE else View.VISIBLE
        hint(root.context.getString(R.string.free_hint))
        hidden(blocks)
    }

    fun hint(text: String) {
        hintView?.text = text
    }

    /** Un bouton « + Musique » par bloc masqué. */
    fun hidden(blocks: List<FreeBlock>) {
        val container = chips ?: return
        container.removeAllViews()
        blocks.filter { it.hidden }.forEach { block ->
            val chip = LayoutInflater.from(
                root.context,
            ).inflate(R.layout.item_free_hidden, container, false) as TextView
            val name = root.context.getString(FreeLayoutEditor.LABELS.getValue(block.id))
            chip.text = root.context.getString(R.string.free_show, name)
            chip.setOnClickListener { editor.show(block.id) }
            container.addView(chip)
        }
    }
}
