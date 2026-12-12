package com.fasosoft.vera.mobile.ui

import android.content.res.ColorStateList
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.data.Tone
import com.fasosoft.vera.mobile.motion.growX

/** Couleurs des maquettes pour chaque [Tone], et jauges dont on règle le remplissage. */
internal object Tones {
    private const val GAUGE_STEPS = 1000f

    @ColorRes
    fun color(tone: Tone): Int = when (tone) {
        Tone.DANGER -> R.color.vm_danger
        Tone.WARNING -> R.color.vm_warning
        Tone.ACCENT -> R.color.vm_accent
        Tone.POSITIVE -> R.color.vm_positive
        Tone.NEUTRAL -> R.color.vm_text_soft
    }

    fun text(view: TextView, tone: Tone) = view.setTextColor(ContextCompat.getColor(view.context, color(tone)))

    /** Pastille colorée (fond plein, texte sombre), comme les badges des papiers et des trajets. */
    fun badge(view: TextView, tone: Tone) {
        view.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(view.context, color(tone)))
    }

    /**
     * Jauge : [gauge] est dans une piste `LinearLayout` horizontale ; [fraction] de 0 à 1. Elle se
     * remplit depuis zéro après [delay] ms.
     */
    fun gauge(gauge: View, fraction: Double, tone: Tone, delay: Long) {
        val track = gauge.parent as? LinearLayout ?: return
        track.weightSum = GAUGE_STEPS
        gauge.layoutParams = (gauge.layoutParams as LinearLayout.LayoutParams).apply {
            weight = (fraction.coerceIn(0.0, 1.0) * GAUGE_STEPS).toFloat()
        }
        gauge.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(gauge.context, color(tone)))
        gauge.growX(delay)
    }
}
