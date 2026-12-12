package com.fasosoft.vera.launcher

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.feature.launcher.FreeBlock
import com.fasosoft.vera.feature.launcher.FreeLayout
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.support.DiagnosticLog
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.views.SynapseBackdropView

/**
 * Accueil libre du thème Synapse (v0.57, ADR 0035) : place les blocs selon la disposition
 * enregistrée, et le mode édition (bouton de l'en-tête ou appui long sur le fond, à l'arrêt
 * seulement) : glisser, redimensionner, masquer, grille, réinitialiser. Une position qui chevauche
 * un autre bloc est refusée : le bloc revient où il était.
 */
class FreeLayoutEditor(private val root: View, private val preferences: VeraPreferences) : FreeBlockView.Listener {
    private val context = root.context
    private val views = blockViews(root.findViewById(R.id.synapseCanvas))
    private val backdrop = root.findViewById<SynapseBackdropView>(R.id.synapseBackdrop)
    private val toolbar = FreeLayoutToolbar(root, this)
    private var blocks = FreeLayout.decode(preferences.freeLayout)

    /** v0.61 : dispositions d'avant chaque modification de cette séance d'édition, pour « Annuler ». */
    private val history = ArrayDeque<List<FreeBlock>>()

    var editing = false
        private set

    init {
        views.forEach { view ->
            view.listener = this
            view.label = context.getString(LABELS.getValue(view.blockId))
        }
        apply()
        root.findViewById<View>(R.id.synapseEdit)?.setOnClickListener { start() }
        root.findViewById<View>(R.id.synapseCanvas)?.setOnLongClickListener {
            start()
            true
        }
    }

    /** Mode édition, seulement à l'arrêt (comme la saisie au clavier, au-dessus de 10 km/h). */
    fun start() {
        if ((VeraState.speed.value.speedKmh ?: 0) >= MOVING_KMH) {
            Toast.makeText(context, R.string.free_stopped_only, Toast.LENGTH_LONG).show()
            return
        }
        editing = true
        history.clear()
        views.forEach { it.editing = true }
        backdrop?.grid = toolbar.grid
        toolbar.show(true, blocks)
    }

    fun stop() {
        if (!editing) return
        editing = false
        views.forEach { it.editing = false }
        backdrop?.grid = false
        toolbar.show(false, blocks)
    }

    /** La voiture roule : le mode édition se referme. */
    fun onSpeed(kmh: Int?) {
        if (editing && (kmh ?: 0) >= MOVING_KMH) stop()
    }

    fun grid(on: Boolean) {
        backdrop?.grid = on && editing
    }

    override fun changed(view: FreeBlockView, block: FreeBlock, done: Boolean) {
        val collides = FreeLayout.collides(block, blocks)
        if (!done) {
            place(view, block)
            view.refused = collides
            return
        }
        view.refused = false
        if (collides) {
            place(view, view.block)
            toolbar.hint(context.getString(R.string.free_refused, view.label))
        } else {
            save(blocks.with(block))
            toolbar.hint(context.getString(R.string.free_placed, view.label))
        }
    }

    override fun hide(view: FreeBlockView) {
        save(blocks.with(view.block.copy(hidden = true)))
        toolbar.hint(context.getString(R.string.free_hidden, view.label))
    }

    /** Remet un bloc masqué ; à sa place de départ si l'ancienne est prise, sinon il reste masqué. */
    fun show(id: String) {
        val current = blocks.first { it.id == id }.copy(hidden = false)
        val placed = listOf(current, FreeLayout.start(id)).firstOrNull { !FreeLayout.collides(it, blocks) }
        val name = context.getString(LABELS.getValue(id))
        if (placed == null) {
            toolbar.hint(context.getString(R.string.free_no_room, name))
        } else {
            save(blocks.with(placed))
            toolbar.hint(context.getString(R.string.free_shown, name))
        }
    }

    fun reset() {
        save(FreeLayout.START)
        toolbar.hint(context.getString(R.string.free_reset_done))
    }

    /** v0.61 : revient à la disposition d'avant la dernière modification (Réinitialiser compris). */
    fun undo() {
        val previous = history.removeLastOrNull()
        if (previous == null) {
            toolbar.hint(context.getString(R.string.free_undo_nothing))
            return
        }
        save(previous, remember = false)
        toolbar.hint(context.getString(R.string.free_undo_done))
    }

    private fun save(next: List<FreeBlock>, remember: Boolean = true) {
        if (remember && next != blocks) {
            history.addLast(blocks)
            if (history.size > HISTORY) history.removeFirst()
        }
        blocks = next
        preferences.freeLayout = FreeLayout.encode(blocks)
        DiagnosticLog.info(Area.APP, "Accueil libre : disposition enregistrée")
        apply()
    }

    private fun apply() {
        views.forEach { view ->
            val block = blocks.firstOrNull { it.id == view.blockId } ?: return@forEach
            view.block = block
            view.visibility = if (block.hidden) View.GONE else View.VISIBLE
            place(view, block)
        }
        toolbar.hidden(blocks)
    }

    private fun place(view: FreeBlockView, block: FreeBlock) {
        val params = view.layoutParams as FrameLayout.LayoutParams
        params.width = context.dp(block.w.toFloat()).toInt()
        params.height = context.dp(block.h.toFloat()).toInt()
        params.leftMargin = context.dp(block.x.toFloat()).toInt()
        params.topMargin = context.dp(block.y.toFloat()).toInt()
        view.layoutParams = params
    }

    companion object {
        private const val MOVING_KMH = 10
        private const val HISTORY = 30

        /** v0.61 : « Vera, modifie l'accueil » ouvre l'accueil avec cet extra. */
        const val EXTRA_EDIT = "com.fasosoft.vera.EDIT_HOME"

        /** Mode édition demandé à la voix : seulement dans Synapse, et à l'arrêt ([start]). */
        fun fromVoice(activity: android.app.Activity, editor: FreeLayoutEditor?, intent: android.content.Intent?) {
            if (intent?.getBooleanExtra(EXTRA_EDIT, false) != true) return
            intent.removeExtra(EXTRA_EDIT)
            if (editor == null) {
                Toast.makeText(activity, R.string.free_synapse_only, Toast.LENGTH_LONG).show()
            } else {
                editor.start()
            }
        }
        val LABELS = mapOf(
            "rail" to R.string.free_block_rail,
            "core" to R.string.free_block_core,
            "speed" to R.string.free_block_speed,
            "media" to R.string.free_block_media,
            "car" to R.string.free_block_car,
            "trip" to R.string.free_block_trip,
        )

        private fun blockViews(canvas: ViewGroup?): List<FreeBlockView> =
            (0 until (canvas?.childCount ?: 0)).mapNotNull { canvas?.getChildAt(it) as? FreeBlockView }
    }
}

/** La disposition avec [block] à la place du bloc de même nom. */
private fun List<FreeBlock>.with(block: FreeBlock): List<FreeBlock> = map { if (it.id == block.id) block else it }
