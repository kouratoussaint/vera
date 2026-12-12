package com.fasosoft.vera.mobile.screens

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.view.updatePadding
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.data.Tone
import com.fasosoft.vera.mobile.databinding.ItemLineBinding
import com.fasosoft.vera.mobile.motion.dp
import com.fasosoft.vera.mobile.ui.Tones

/** Une ligne à icône : points à régler, codes défaut. */
internal class Line(@DrawableRes val icon: Int, val tone: Tone, val title: String, val detail: String? = null)

/** Lignes communes des écrans de données : ligne à icône, texte d'une carte vide, note en bas. */
internal object Rows {
    private const val NOTE_DP = 14f
    private const val NOTE_SP = 15f
    private const val FOOTNOTE_SP = 13f

    fun line(parent: ViewGroup, inflater: LayoutInflater, line: Line) {
        val row = ItemLineBinding.inflate(inflater, parent, true)
        row.lineIcon.setImageResource(line.icon)
        row.lineIcon.setColorFilter(ContextCompat.getColor(parent.context, Tones.color(line.tone)))
        row.lineTitle.text = line.title
        if (line.detail != null) {
            row.lineDetail.text = line.detail
            row.lineDetail.visibility = View.VISIBLE
        }
    }

    /** Texte d'une carte sans ligne (« Aucun papier… »). */
    fun note(parent: ViewGroup, @StringRes text: Int) {
        val view = TextView(parent.context)
        view.setText(text)
        view.setTextColor(ContextCompat.getColor(parent.context, R.color.vm_text_secondary))
        view.textSize = NOTE_SP
        view.updatePadding(top = parent.dp(NOTE_DP / 2).toInt(), bottom = parent.dp(NOTE_DP).toInt())
        parent.addView(view)
    }

    /** Petite note sous les cartes (maquette MobileSuivi : « Un entretien marqué fait… »). */
    fun footnote(parent: LinearLayout, @StringRes text: Int) {
        val view = TextView(parent.context)
        view.setText(text)
        view.setTextColor(ContextCompat.getColor(parent.context, R.color.vm_text_secondary))
        view.textSize = FOOTNOTE_SP
        view.updatePadding(top = parent.dp(NOTE_DP).toInt())
        parent.addView(view)
    }
}
