package com.fasosoft.vera.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import androidx.core.graphics.ColorUtils
import com.fasosoft.vera.R
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.themeColor
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * « Cœur » de Vera du thème Synapse (v0.57) : anneau pointillé et six nœuds qui tournent
 * lentement, deux arcs en sens inverse et une lueur qui respire, autour du logo. 20 images par
 * seconde au plus, et seulement quand la vue est visible.
 */
class SynapseCoreView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    View(context, attrs) {
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val accent = context.themeColor(R.attr.veraAccent)
    private val accent2 = context.themeColor(R.attr.veraAccent2)
    private val arc = RectF()
    private val started = SystemClock.uptimeMillis()

    override fun onDraw(canvas: Canvas) {
        val seconds = (SystemClock.uptimeMillis() - started) / MILLIS
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f
        stroke.pathEffect = null
        stroke.strokeWidth = context.dp(1f)
        stroke.color = ColorUtils.setAlphaComponent(context.themeColor(R.attr.veraTextSecondary), TRACK_ALPHA)
        canvas.drawCircle(cx, cy, r * OUTER, stroke)
        // Anneau pointillé et nœuds : un tour en 24 s
        canvas.save()
        canvas.rotate(seconds * FULL / SLOW_TURN, cx, cy)
        stroke.strokeWidth = context.dp(2f)
        stroke.color = accent
        stroke.pathEffect = DashPathEffect(floatArrayOf(context.dp(2f), context.dp(DASH_GAP)), 0f)
        canvas.drawCircle(cx, cy, r * DASHED, stroke)
        fill.color = accent2
        for (node in 0 until NODES) {
            val angle = Math.toRadians((node * FULL / NODES).toDouble())
            canvas.drawCircle(
                cx + r * NODE * cos(angle).toFloat(),
                cy + r * NODE * sin(angle).toFloat(),
                context.dp(NODE_DOT),
                fill,
            )
        }
        canvas.restore()
        // Deux arcs en sens inverse : un tour en 14 s
        stroke.pathEffect = null
        stroke.strokeWidth = context.dp(ARC_WIDTH)
        val turn = -seconds * FULL / FAST_TURN
        arc.set(cx - r * ARC, cy - r * ARC, cx + r * ARC, cy + r * ARC)
        stroke.color = accent
        canvas.drawArc(arc, ARC1_START + turn, ARC_SWEEP, false, stroke)
        stroke.color = accent2
        canvas.drawArc(arc, ARC2_START + turn, ARC_SWEEP, false, stroke)
        // Lueur qui respire (2,4 s)
        val breath = (sin(seconds * 2 * Math.PI / BREATH) + 1) / 2
        fill.color = ColorUtils.setAlphaComponent(accent2, (GLOW_MIN + GLOW_RANGE * breath).toInt())
        canvas.drawCircle(cx, cy, r * GLOW, fill)
        if (isShown) postInvalidateDelayed(FRAME_MS)
    }

    private companion object {
        const val MILLIS = 1_000f
        const val FULL = 360f
        const val SLOW_TURN = 24f
        const val FAST_TURN = 14f
        const val BREATH = 2.4
        const val NODES = 6
        const val OUTER = 0.95f
        const val DASHED = 0.87f
        const val NODE = 0.78f
        const val ARC = 0.66f
        const val GLOW = 0.53f
        const val ARC1_START = 200f
        const val ARC2_START = 20f
        const val ARC_SWEEP = 120f
        const val DASH_GAP = 10f
        const val TRACK_ALPHA = 46
        const val GLOW_MIN = 18
        const val GLOW_RANGE = 26
        const val FRAME_MS = 50L
        const val NODE_DOT = 4f
        const val ARC_WIDTH = 4f
    }
}
