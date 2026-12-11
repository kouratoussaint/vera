package com.fasosoft.vera.fuel

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.followup.FuelSpeech
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.ui.themeFont

/**
 * Courbe du carburant (v0.44) : un point par plein complet, hauteur = litres aux 100 km depuis le
 * plein précédent. Le dernier point est plus gros ; le plus haut et le plus bas sont écrits à gauche.
 */
class ConsumptionCurveView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    View(context, attrs) {
    private var values: List<Double> = emptyList()
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.themeColor(R.attr.veraAccent)
        style = Paint.Style.STROKE
        strokeWidth = context.dp(LINE_DP)
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.themeColor(R.attr.veraAccent) }
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.themeColor(R.attr.veraTrack)
        strokeWidth = context.dp(1f)
    }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.themeColor(R.attr.veraTextSecondary)
        textSize = context.dp(LABEL_SP)
        typeface = context.themeFont(R.attr.veraFontMedium)
    }
    private val path = Path()

    /** Consommations des derniers pleins complets, du plus ancien au plus récent. */
    fun setValues(consumptions: List<Double>) {
        values = consumptions.takeLast(SHOWN)
        contentDescription = values.joinToString(", ") { "${FuelSpeech.decimal(it)} litres aux 100" }
        visibility = if (values.size >= 2) VISIBLE else GONE
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (values.size < 2) return
        val max = values.max()
        val min = values.min()
        val span = (max - min).takeIf { it > 0 } ?: 1.0
        val left = label.measureText("00,0") + context.dp(GAP_DP)
        val radius = context.dp(DOT_DP)
        val top = label.textSize / 2 + radius
        val bottom = height - label.textSize / 2 - radius
        val right = width - radius * 2
        canvas.drawLine(left, top, right, top, track)
        canvas.drawLine(left, bottom, right, bottom, track)
        canvas.drawText(FuelSpeech.decimal(max), 0f, top + label.textSize / THIRD, label)
        canvas.drawText(FuelSpeech.decimal(min), 0f, bottom + label.textSize / THIRD, label)
        val step = (right - left) / (values.size - 1)
        path.reset()
        values.forEachIndexed { i, value ->
            val x = left + i * step
            val y = (bottom - (bottom - top) * ((value - min) / span)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, line)
        values.forEachIndexed { i, value ->
            val x = left + i * step
            val y = (bottom - (bottom - top) * ((value - min) / span)).toFloat()
            canvas.drawCircle(x, y, if (i == values.lastIndex) radius * 2 else radius, dot)
        }
    }

    private companion object {
        const val SHOWN = 12
        const val LINE_DP = 3f
        const val DOT_DP = 4f
        const val GAP_DP = 12f
        const val LABEL_SP = 16f
        const val THIRD = 3f
    }
}
