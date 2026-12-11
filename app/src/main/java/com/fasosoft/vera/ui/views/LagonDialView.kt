package com.fasosoft.vera.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import androidx.core.graphics.ColorUtils
import com.fasosoft.vera.R
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.themeColor
import kotlin.math.min
import kotlin.math.sin

/**
 * Cadran du thème Lagon (v0.50, ADR 0031) : disque, anneau, voiture vue de dessus et deux lignes
 * de route. Quand la voiture roule, les lignes défilent sous elle, d'autant plus vite qu'elle va
 * vite, et la voiture vibre à peine ; à l'arrêt, tout se fige. Au plus 30 images par seconde.
 */
class LagonDialView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    View(context, attrs),
    SpeedDial {
    private val accent = context.themeColor(R.attr.veraAccent)
    private val disc = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val lane = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = context.dp(LANE_WIDTH)
        color = ColorUtils.setAlphaComponent(accent, LANE_ALPHA)
    }
    private val car = context.getDrawable(R.drawable.car_top_solid)
    private val dash = context.dp(DASH)
    private var travelled = 0f
    private var lastFrame = 0L

    /** Vitesse lue par le GPS ; 0 ou moins : la voiture est à l'arrêt. */
    override var speedKmh: Int = 0
        set(value) {
            if (field == value) return
            field = value
            lastFrame = 0L
            invalidate()
        }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        disc.shader = RadialGradient(
            w / 2f,
            h * GLOW_Y,
            min(w, h) * GLOW_RADIUS,
            context.themeColor(R.attr.veraSurface),
            context.themeColor(R.attr.veraBackground),
            Shader.TileMode.CLAMP,
        )
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val radius = min(width, height) / 2f - context.dp(HALO_GAP)
        canvas.drawCircle(cx, cy, radius, disc)
        ring(canvas, radius + context.dp(HALO_GAP) / 2, HALO_ALPHA, HALO_WIDTH)
        ring(canvas, radius, RING_ALPHA, RING_WIDTH)
        ring.color = ColorUtils.setAlphaComponent(context.themeColor(R.attr.veraText), TRACK_ALPHA)
        ring.strokeWidth = context.dp(TRACK_WIDTH)
        canvas.drawCircle(cx, cy, radius - context.dp(TRACK_INSET), ring)
        advance()
        lane.pathEffect = DashPathEffect(floatArrayOf(dash, dash), 2 * dash - travelled % (2 * dash))
        val top = cy + context.dp(LANE_TOP)
        val bottom = cy + context.dp(LANE_BOTTOM)
        val side = context.dp(LANE_SIDE)
        canvas.drawLine(cx - side, top, cx - side, bottom, lane)
        canvas.drawLine(cx + side, top, cx + side, bottom, lane)
        val bob = if (moving) sin(travelled / dash * BOB_RATE) * context.dp(BOB) else 0f
        val halfW = context.dp(CAR_WIDTH) / 2
        val halfH = context.dp(CAR_HEIGHT) / 2
        val carY = cy + context.dp(CAR_CENTER) + bob
        car?.setBounds((cx - halfW).toInt(), (carY - halfH).toInt(), (cx + halfW).toInt(), (carY + halfH).toInt())
        car?.draw(canvas)
        if (moving && isShown) postInvalidateDelayed(FRAME_MS)
    }

    private val moving: Boolean get() = speedKmh > 0

    /** Distance parcourue par les lignes depuis l'image précédente : proportionnelle à la vitesse. */
    private fun advance() {
        val now = SystemClock.uptimeMillis()
        if (moving && lastFrame != 0L) {
            travelled += (now - lastFrame) / MS_PER_S * speedKmh * context.dp(DP_PER_KMH)
        }
        lastFrame = if (moving) now else 0L
    }

    private fun ring(canvas: Canvas, radius: Float, alpha: Int, widthDp: Float) {
        ring.color = ColorUtils.setAlphaComponent(accent, alpha)
        ring.strokeWidth = context.dp(widthDp)
        canvas.drawCircle(width / 2f, height / 2f, radius, ring)
    }

    private companion object {
        const val FRAME_MS = 33L
        const val MS_PER_S = 1000f
        const val DP_PER_KMH = 3f
        const val HALO_GAP = 14f
        const val HALO_ALPHA = 56
        const val HALO_WIDTH = 2f
        const val RING_ALPHA = 140
        const val RING_WIDTH = 3f
        const val TRACK_ALPHA = 26
        const val TRACK_WIDTH = 10f
        const val TRACK_INSET = 16f
        const val GLOW_Y = 0.35f
        const val GLOW_RADIUS = 0.6f
        const val LANE_WIDTH = 4f
        const val LANE_ALPHA = 140
        const val LANE_SIDE = 50f
        const val LANE_TOP = -54f
        const val LANE_BOTTOM = 80f
        const val DASH = 22f
        const val CAR_WIDTH = 60f
        const val CAR_HEIGHT = 120f
        const val CAR_CENTER = 10f
        const val BOB = 1.5f
        const val BOB_RATE = 0.9f
    }
}
