package com.fasosoft.vera.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.followup.TrackPoint
import com.fasosoft.vera.feature.followup.TrackShape
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.themeColor

/**
 * Tracé d'un trajet (v0.62), sans fond de carte ni internet : la ligne du trajet à l'échelle,
 * nord en haut, départ en vert et arrivée en rouge. Avec deux points seulement (départ et
 * arrivée), un trait droit relie les deux.
 */
class TrackView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    var points: List<TrackPoint> = emptyList()
        set(value) {
            field = value
            contentDescription = context.getString(R.string.trip_places_track_cd, value.size)
            invalidate()
        }

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.dp(LINE_DP)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = context.themeColor(R.attr.veraAccent)
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val shape = TrackShape.project(points, width.toFloat(), height.toFloat(), context.dp(MARGIN_DP))
        if (shape.isEmpty()) return
        path.reset()
        shape.forEachIndexed { index, (x, y) -> if (index == 0) path.moveTo(x, y) else path.lineTo(x, y) }
        canvas.drawPath(path, line)
        mark(canvas, shape.first(), R.attr.veraPositive)
        mark(canvas, shape.last(), R.attr.veraDanger)
    }

    private fun mark(canvas: Canvas, at: Pair<Float, Float>, color: Int) {
        dot.color = context.themeColor(color)
        canvas.drawCircle(at.first, at.second, context.dp(DOT_DP), dot)
    }

    private companion object {
        const val LINE_DP = 5f
        const val DOT_DP = 10f
        const val MARGIN_DP = 28f
    }
}
