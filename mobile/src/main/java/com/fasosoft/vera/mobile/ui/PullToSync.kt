package com.fasosoft.vera.mobile.ui

import android.annotation.SuppressLint
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ScrollView
import android.widget.TextView
import com.fasosoft.vera.mobile.R

/**
 * Dev Vera Mobile, Vera Mobile 0.18 (planche MobileBilanExport) : tirer l'écran vers le bas, en
 * haut de la page, synchronise. Le contenu descend avec le doigt, la pastille « Relâche pour
 * synchroniser » apparaît au-delà du seuil ; relâché après le seuil, [sync] est appelé. Le geste
 * ne prend la main que s'il part du haut de la page et descend, sinon la page défile comme avant.
 */
internal class PullToSync private constructor(
    private val scroll: ScrollView,
    private val hint: TextView,
    private val sync: () -> Unit,
) {
    private val density = scroll.resources.displayMetrics.density
    private var startY = -1f
    private var pulling = false

    @SuppressLint("ClickableViewAccessibility")
    private fun attach() {
        scroll.setOnTouchListener { _, event -> touch(event) }
    }

    private fun touch(event: MotionEvent): Boolean = when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
            startY = if (scroll.scrollY == 0) event.rawY else -1f
            false
        }
        MotionEvent.ACTION_MOVE -> move(event.rawY)
        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> release(event.actionMasked == MotionEvent.ACTION_UP)
        else -> false
    }

    private fun move(y: Float): Boolean {
        // La page peut avoir pris le geste sans que l'appui nous soit passé : on part d'ici, en haut
        if (startY < 0f && scroll.scrollY == 0) startY = y
        val pull = if (startY < 0f) 0f else ((y - startY) * DAMPING).coerceIn(0f, MAX_DP * density)
        pulling = pull > SLOP_DP * density
        if (pulling) show(pull)
        return pulling
    }

    private fun show(pull: Float) {
        scroll.getChildAt(0)?.translationY = pull
        hint.visibility = View.VISIBLE
        hint.alpha = (pull / (THRESHOLD_DP * density)).coerceAtMost(1f)
        hint.setText(if (ready(pull)) R.string.pull_to_sync else R.string.pull_to_sync_more)
    }

    private fun release(up: Boolean): Boolean {
        val child = scroll.getChildAt(0)
        val pull = child?.translationY ?: 0f
        val was = pulling
        startY = -1f
        pulling = false
        child?.animate()?.translationY(0f)?.setDuration(BACK_MS)?.start()
        hint.visibility = View.GONE
        if (was && up && ready(pull)) sync()
        return was
    }

    private fun ready(pull: Float) = pull >= THRESHOLD_DP * density

    companion object {
        private const val DAMPING = 0.5f
        private const val SLOP_DP = 8
        private const val THRESHOLD_DP = 72
        private const val MAX_DP = 120
        private const val BACK_MS = 180L
        private const val TOP_DP = 64

        /** Ajoute le geste à [scroll] ; la pastille est posée en haut de [frame], le parent de la page. */
        fun attach(scroll: ScrollView, frame: FrameLayout, sync: () -> Unit) {
            val hint = LayoutInflater.from(frame.context).inflate(R.layout.view_pull_hint, frame, false) as TextView
            val params = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.CENTER_HORIZONTAL,
            )
            params.topMargin = (TOP_DP * frame.resources.displayMetrics.density).toInt()
            frame.addView(hint, params)
            Icons.lead(hint, R.drawable.ic_vm_sync, ICON_DP, R.color.vm_accent)
            PullToSync(scroll, hint, sync).attach()
        }

        private const val ICON_DP = 18
    }
}
