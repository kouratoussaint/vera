package com.fasosoft.vera.trips

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.fasosoft.vera.R
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.ui.themeFont

/**
 * Graphique du carnet (v0.29) : une barre par jour du mois, hauteur = kilomètres du jour. Le jour
 * en cours est de la couleur d'action, les autres plus discrets ; le maximum est écrit en haut.
 * v0.77 : plus compact (texte de 13 sp) et le jour du trajet choisi ([highlight]) à l'accent.
 */
class DailyBarsView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private var values: List<Double> = emptyList()
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG)
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.themeColor(R.attr.veraTrack) }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.themeColor(R.attr.veraTextSecondary)
        textSize = context.dp(LABEL_SP)
        typeface = context.themeFont(R.attr.veraFontMedium)
    }
    private val accent = context.themeColor(R.attr.veraAccent)
    private val soft = context.themeColor(R.attr.veraAccentSoft)
    private val rect = RectF()

    /** v0.77 : jour du mois à mettre en avant (1 = le premier), null : aujourd'hui. */
    var highlight: Int? = null
        set(value) {
            field = value
            invalidate()
        }

    /** Kilomètres de chaque jour du mois, du premier à aujourd'hui. */
    fun setValues(days: List<Double>) {
        values = days
        contentDescription = days.mapIndexed { i, km -> "${i + 1} : ${km.toInt()} km" }.joinToString(", ")
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val top = label.textSize * LINE
        val bottom = height - label.textSize * LINE
        val slot = width / DAYS_SHOWN.toFloat()
        val gap = slot * GAP
        val max = values.maxOrNull()?.takeIf { it > 0 } ?: 1.0
        canvas.drawText(context.getString(R.string.trips_chart_max, max.toInt()), 0f, label.textSize, label)
        val hot = highlight?.minus(1) ?: values.lastIndex
        for (day in 0 until DAYS_SHOWN) {
            val x = day * slot + gap / 2
            rect.set(x, top, x + slot - gap, bottom)
            canvas.drawRoundRect(rect, RADIUS, RADIUS, track)
            val km = values.getOrNull(day)?.takeIf { it > 0 } ?: continue
            bar.color = if (day == hot) accent else soft.withMinAlpha()
            rect.set(x, bottom - ((bottom - top) * (km / max)).toFloat(), x + slot - gap, bottom)
            canvas.drawRoundRect(rect, RADIUS, RADIUS, bar)
        }
        MARKS.forEach { day ->
            canvas.drawText(day.toString(), (day - 1) * slot + gap / 2, height.toFloat() - label.descent(), label)
        }
    }

    /** Les barres passées restent visibles même si la teinte douce du thème est très claire. */
    private fun Int.withMinAlpha(): Int = if (android.graphics.Color.alpha(this) < MIN_ALPHA) {
        android.graphics.Color.argb(
            MIN_ALPHA,
            android.graphics.Color.red(accent),
            android.graphics.Color.green(accent),
            android.graphics.Color.blue(accent),
        )
    } else {
        this
    }

    private companion object {
        const val DAYS_SHOWN = 31
        const val GAP = 0.25f
        const val RADIUS = 4f
        const val LABEL_SP = 13f
        const val MIN_ALPHA = 140
        const val LINE = 1.45f
        val MARKS = listOf(1, 10, 20, 30)
    }
}
