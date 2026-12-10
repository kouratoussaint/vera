package com.fasosoft.vera.ui.views

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import com.fasosoft.vera.R
import com.fasosoft.vera.ui.Motion
import com.fasosoft.vera.ui.themeColor
import kotlin.math.min

/**
 * Anneau de vitesse d'Harmattan (maquette : 210 dp) : bord de 12 dp à la couleur d'action, puis
 * une bande du fond de 6 dp et un filet de 2 dp. Rouge pendant une alerte.
 */
class SpeedRingView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = context.themeColor(R.attr.veraPanelStroke)
    }

    var alerting: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        val unit = min(width, height) / DESIGN_SIZE
        val cx = width / 2f
        val cy = height / 2f
        border.color = context.themeColor(if (alerting) R.attr.veraDanger else R.attr.veraAccent)
        border.strokeWidth = BORDER * unit
        canvas.drawCircle(cx, cy, (DESIGN_SIZE / 2 - BORDER / 2) * unit, border)
        rule.strokeWidth = RULE * unit
        canvas.drawCircle(cx, cy, (DESIGN_SIZE / 2 - BORDER - GAP - RULE / 2) * unit, rule)
    }

    private companion object {
        const val DESIGN_SIZE = 210f
        const val BORDER = 12f
        const val GAP = 6f
        const val RULE = 2f
    }
}

/**
 * Score de santé en anneau (maquette Harmattan : 110 dp, anneau de 12 dp) : la part du score à la
 * couleur de l'état, le reste en filet.
 */
class ScoreRingView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = context.themeColor(R.attr.veraPanelStroke)
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val oval = RectF()
    private var score = 0f
    private var filled = false

    /** À la première valeur, l'anneau se remplit en 600 ms (v0.16) ; ensuite il suit sans animation. */
    fun setScore(value: Int, colorAttr: Int) {
        val target = value.coerceIn(0, MAX).toFloat()
        arc.color = context.themeColor(colorAttr)
        if (!filled && Motion.allowed()) {
            filled = true
            ValueAnimator.ofFloat(0f, target).apply {
                duration = FILL_MS
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    score = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
            return
        }
        filled = true
        score = target
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val unit = min(width, height) / DESIGN_SIZE
        val inset = WIDTH * unit / 2
        oval.set(inset, inset, width - inset, height - inset)
        track.strokeWidth = WIDTH * unit
        arc.strokeWidth = WIDTH * unit
        canvas.drawArc(oval, 0f, FULL, false, track)
        canvas.drawArc(oval, TOP, FULL * score / MAX, false, arc)
    }

    private companion object {
        const val DESIGN_SIZE = 110f
        const val WIDTH = 12f
        const val MAX = 100
        const val FILL_MS = 600L
        const val FULL = 360f
        const val TOP = -90f
    }
}

/** Courbe d'un capteur (maquette Carbone : 200 × 48, trait de 2,5), étirée sur la largeur. */
class SparklineView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }
    private val path = android.graphics.Path()
    private var values: List<Double> = emptyList()

    fun setValues(points: List<Double>, color: Int) {
        values = points
        paint.color = color
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (values.size < 2) return
        paint.strokeWidth = height / DESIGN_HEIGHT * STROKE
        val low = values.min()
        val high = values.max()
        val span = (high - low).takeIf { it > 0 } ?: 1.0
        val top = paint.strokeWidth
        val usable = height - 2 * top
        path.reset()
        values.forEachIndexed { index, value ->
            val x = width * index / (values.size - 1f)
            val y = (top + usable * (1 - (value - low) / span)).toFloat()
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, paint)
    }

    private companion object {
        const val DESIGN_HEIGHT = 48f
        const val STROKE = 2.5f
    }
}
