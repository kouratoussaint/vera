package com.fasosoft.vera.mobile.screens

import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.StyleSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.changes.ChangeQueue
import com.fasosoft.vera.mobile.changes.ChangeWords
import com.fasosoft.vera.mobile.data.Tone
import com.fasosoft.vera.mobile.databinding.ViewListCardBinding
import com.fasosoft.vera.mobile.databinding.ViewPendingBinding
import com.fasosoft.vera.mobile.motion.dp
import com.fasosoft.vera.mobile.sound.Sound

/**
 * Ce qui attend Vera (maquette MobileReglages) : « 2 changements en attente : un plein et le seuil
 * Route. Vera les appliquera à l'arrêt. » ; les refus de Vera et leur motif ; le bouton flottant.
 */
internal object PendingViews {
    private const val FAB_MARGIN_DP = 18f
    private const val FAB_HEIGHT_DP = 56f

    fun banner(b: ViewPendingBinding) {
        val open = ChangeQueue.open(b.root.context)
        val count = ChangeWords.count(open)
        b.root.visibility = if (count == null) View.GONE else View.VISIBLE
        if (count == null) return
        val text = SpannableStringBuilder(count)
        text.setSpan(StyleSpan(Typeface.BOLD), 0, count.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        text.append(" : ").append(ChangeWords.detail(open))
        b.pendingText.text = text
    }

    /** Refusés par Vera, avec leur motif ; « Effacer » les retire de la file. */
    fun rejected(parent: ViewGroup, inflater: LayoutInflater, actions: ScreenActions) {
        val rejected = ChangeQueue.rejected(parent.context)
        if (rejected.isEmpty()) return
        val card = ViewListCardBinding.inflate(inflater, parent, true)
        card.cardTitle.setText(R.string.rejected_title)
        rejected.forEach {
            Rows.line(
                card.cardRows,
                inflater,
                Line(R.drawable.ic_vm_alert, Tone.DANGER, it.label, ChangeWords.reason(it.reason)),
            )
        }
        SettingRows.link(inflater, card.cardRows, Setting(R.drawable.ic_vm_close, R.string.rejected_clear)) {
            actions.play(Sound.TAP)
            ChangeQueue.clearRejected(parent.context)
            actions.refresh()
        }
    }

    /** Bouton flottant en bas à droite (maquette MobileCarburant : « Ajouter un plein »). */
    fun fab(content: View, label: Int, click: () -> Unit): View {
        val context = content.context
        val frame = FrameLayout(context)
        frame.addView(
            content,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
        )
        val button = LayoutInflater.from(context).inflate(R.layout.view_fab, frame, false) as TextView
        button.setText(label)
        button.setOnClickListener { click() }
        val margin = frame.dp(FAB_MARGIN_DP).toInt()
        frame.addView(
            button,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, frame.dp(FAB_HEIGHT_DP).toInt()).apply {
                gravity = android.view.Gravity.BOTTOM or android.view.Gravity.END
                setMargins(margin, margin, margin, margin)
            },
        )
        return frame
    }
}
