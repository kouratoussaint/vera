package com.fasosoft.vera.mobile.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.motion.Motion

/** Interrupteur des maquettes : piste cyan quand il est ouvert, rond qui glisse (200 ms). */
class ToggleView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val density = resources.displayMetrics.density
    private val trackOn = fill(R.color.vm_accent)
    private val trackOff = fill(R.color.vm_track)
    private val knob = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    private val box = RectF()
    private var position = 0f

    var on: Boolean = false
        private set

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun set(value: Boolean, animate: Boolean = true) {
        on = value
        val target = if (value) 1f else 0f
        val duration = if (animate) Motion.ms(context, Motion.SMALL_MS) else 0L
        if (duration == 0L) {
            position = target
            invalidate()
            return
        }
        android.animation.ValueAnimator.ofFloat(position, target).apply {
            this.duration = duration
            interpolator = Motion.curve
            addUpdateListener {
                position = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension((WIDTH * density).toInt(), (HEIGHT * density).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val radius = height / 2f
        box.set(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawRoundRect(box, radius, radius, if (position > HALF) trackOn else trackOff)
        val inset = INSET * density
        val knobRadius = radius - inset
        val x = inset + knobRadius + position * (width - 2 * (inset + knobRadius))
        canvas.drawCircle(x, radius, knobRadius, knob)
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color =
            ContextCompat.getColor(context, color)
    }

    private companion object {
        const val WIDTH = 46f
        const val HEIGHT = 26f
        const val INSET = 3f
        const val HALF = 0.5f
    }
}
