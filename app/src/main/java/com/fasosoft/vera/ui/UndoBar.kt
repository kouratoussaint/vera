package com.fasosoft.vera.ui

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import com.fasosoft.vera.R

/**
 * v0.44 : barre « Supprimé. Annuler » à côté de chaque « Supprimer » (pleins, trajets) : la
 * suppression est faite tout de suite, et « Annuler » la défait pendant cinq secondes.
 * Remplace la fenêtre de confirmation : un appui de moins, et une erreur se rattrape.
 */
internal class UndoBar(activity: Activity) {
    private val view: View = activity.layoutInflater.inflate(R.layout.view_undo, null)
    private val message: TextView = view.findViewById(R.id.undoMessage)
    private val handler = Handler(Looper.getMainLooper())
    private var undo: (() -> Unit)? = null
    private val hide = Runnable {
        undo = null
        view.visibility = View.GONE
    }

    init {
        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
        ).apply { bottomMargin = activity.resources.getDimensionPixelSize(R.dimen.hush_bottom) }
        activity.addContentView(view, params)
        view.visibility = View.GONE
        view.findViewById<View>(R.id.undoAction).setOnClickListener {
            undo?.invoke()
            handler.removeCallbacks(hide)
            hide.run()
        }
    }

    /** Affiche [text] ; « Annuler » appelle [onUndo] s'il est touché dans les cinq secondes. */
    fun show(text: String, onUndo: () -> Unit) {
        undo = onUndo
        message.text = text
        view.visibility = View.VISIBLE
        handler.removeCallbacks(hide)
        handler.postDelayed(hide, SHOWN_MS)
    }

    private companion object {
        const val SHOWN_MS = 5_000L
    }
}
