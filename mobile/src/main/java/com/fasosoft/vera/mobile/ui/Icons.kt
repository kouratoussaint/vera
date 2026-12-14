package com.fasosoft.vera.mobile.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ImageSpan
import android.widget.Button
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import com.fasosoft.vera.mobile.R

/**
 * Dev Vera Mobile, Vera Mobile 0.12 (planche MobileIconesPlus) : les petites icônes au trait devant
 * un titre de carte, une valeur, une famille ou dans un bouton.
 */
internal object Icons {
    private const val GAP_DP = 6
    private const val LABEL_DP = 16
    private const val NARROW_DP = 14
    private const val NARROW_SPACING = 0.06f

    /** Icône à gauche d'un titre ([LABEL_DP] dp, couleur secondaire par défaut) ; null : l'enlève. */
    fun lead(
        view: TextView,
        @DrawableRes icon: Int?,
        sizeDp: Int = LABEL_DP,
        @ColorRes color: Int = R.color.vm_text_secondary,
    ) {
        if (view is Button) {
            centered(view, icon, sizeDp, color)
            return
        }
        val drawable = icon?.let { drawable(view, it, sizeDp, color) }
        view.setCompoundDrawablesRelative(drawable, null, null, null)
        view.compoundDrawablePadding = px(view, GAP_DP)
    }

    /** Titre de carte étroite (moitié d'écran) : icône de 14 dp, lettres un peu moins espacées, une ligne. */
    fun label(view: TextView, @DrawableRes icon: Int) {
        view.letterSpacing = NARROW_SPACING
        view.maxLines = 1
        view.ellipsize = android.text.TextUtils.TruncateAt.END
        lead(view, icon, NARROW_DP)
    }

    /** Dans un bouton pleine largeur, l'icône reste collée au libellé centré (image dans le texte). */
    private fun centered(view: Button, @DrawableRes icon: Int?, sizeDp: Int, @ColorRes color: Int) {
        val label = view.text.toString().trimStart(ICON_MARK, ' ')
        if (icon == null) {
            view.text = label
            return
        }
        val text = SpannableStringBuilder("$ICON_MARK  $label")
        text.setSpan(MiddleSpan(drawable(view, icon, sizeDp, color)), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        view.text = text
        view.contentDescription = label
    }

    private fun drawable(view: TextView, @DrawableRes icon: Int, sizeDp: Int, @ColorRes color: Int): Drawable {
        val drawable = checkNotNull(ContextCompat.getDrawable(view.context, icon)).mutate()
        drawable.setTint(ContextCompat.getColor(view.context, color))
        val size = px(view, sizeDp)
        drawable.setBounds(0, 0, size, size)
        return drawable
    }

    private fun px(view: TextView, dp: Int) = (dp * view.resources.displayMetrics.density).toInt()

    private const val ICON_MARK = '￼'

    /** Image centrée sur la hauteur du texte (ALIGN_CENTER n'existe qu'à partir d'Android 10). */
    private class MiddleSpan(drawable: Drawable) : ImageSpan(drawable) {
        override fun draw(
            canvas: Canvas,
            text: CharSequence?,
            start: Int,
            end: Int,
            x: Float,
            top: Int,
            y: Int,
            bottom: Int,
            paint: Paint,
        ) {
            val metrics = paint.fontMetricsInt
            val shift = y + (metrics.descent + metrics.ascent) / 2 - drawable.bounds.height() / 2
            canvas.save()
            canvas.translate(x, shift.toFloat())
            drawable.draw(canvas)
            canvas.restore()
        }
    }
}
