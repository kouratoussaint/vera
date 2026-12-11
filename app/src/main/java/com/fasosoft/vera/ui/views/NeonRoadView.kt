package com.fasosoft.vera.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import androidx.core.graphics.ColorUtils
import com.fasosoft.vera.R
import com.fasosoft.vera.ui.themeColor
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Route du thème Néon (v0.51, ADR 0032), d'après la maquette : route en perspective, traînées de
 * lumière et voiture vue de l'arrière. En roulant, les traits de la route défilent, les traînées
 * partent du point de fuite et la voiture vibre ; plus vite quand la voiture va plus vite. À
 * l'arrêt, tout se fige. Dessin dans un repère de 700 × 470 ; au plus 30 images par seconde.
 */
class NeonRoadView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    View(context, attrs),
    SpeedDial {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val road = Paint(Paint.ANTI_ALIAS_FLAG)
    private val streakColors = intArrayOf(
        context.themeColor(R.attr.veraAccent),
        context.themeColor(R.attr.veraAccent2),
        context.themeColor(R.attr.veraAccentLight),
        context.themeColor(R.attr.veraText),
    )
    private val streaks = List(STREAKS) { Streak.random(Random(it * SEED + 1)) }
    private val roadPath = Path().apply {
        moveTo(ROAD_TOP_LEFT, HORIZON)
        lineTo(ROAD_TOP_RIGHT, HORIZON)
        lineTo(ROAD_BOTTOM_RIGHT, HEIGHT)
        lineTo(ROAD_BOTTOM_LEFT, HEIGHT)
        close()
    }
    private var travelled = 0f
    private var lastFrame = 0L

    /** Vitesse lue par le GPS ; 0 ou moins : à l'arrêt. */
    override var speedKmh: Int = 0
        set(value) {
            if (field == value) return
            field = value
            lastFrame = 0L
            invalidate()
        }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        road.shader = LinearGradient(
            0f,
            HORIZON,
            0f,
            HEIGHT,
            context.themeColor(R.attr.veraTrack),
            context.themeColor(R.attr.veraBackground),
            Shader.TileMode.CLAMP,
        )
    }

    override fun onDraw(canvas: Canvas) {
        advance()
        val scale = min(width / WIDTH, height / HEIGHT)
        canvas.save()
        canvas.translate((width - WIDTH * scale) / 2, height - HEIGHT * scale)
        canvas.scale(scale, scale)
        drawStreaks(canvas)
        canvas.drawPath(roadPath, road)
        paint.style = Paint.Style.STROKE
        paint.pathEffect = null
        paint.strokeWidth = EDGE
        paint.color = ColorUtils.setAlphaComponent(context.themeColor(R.attr.veraText), EDGE_ALPHA)
        canvas.drawLine(ROAD_TOP_LEFT, HORIZON, ROAD_BOTTOM_LEFT, HEIGHT, paint)
        canvas.drawLine(ROAD_TOP_RIGHT, HORIZON, ROAD_BOTTOM_RIGHT, HEIGHT, paint)
        paint.strokeWidth = LANE
        paint.pathEffect = DashPathEffect(floatArrayOf(DASH, GAP), DASH + GAP - travelled % (DASH + GAP))
        canvas.drawLine(LANE_TOP_LEFT, HORIZON, LANE_BOTTOM_LEFT, HEIGHT, paint)
        canvas.drawLine(LANE_TOP_RIGHT, HORIZON, LANE_BOTTOM_RIGHT, HEIGHT, paint)
        paint.pathEffect = null
        drawCar(canvas)
        canvas.restore()
        if (moving && isShown) postInvalidateDelayed(FRAME_MS)
    }

    private val moving: Boolean get() = speedKmh > 0

    private fun advance() {
        val now = SystemClock.uptimeMillis()
        if (moving && lastFrame != 0L) travelled += (now - lastFrame) / MS_PER_S * speedKmh * UNITS_PER_KMH
        lastFrame = if (moving) now else 0L
    }

    /** Deux volées de traînées décalées d'une demi-période : grossissent et s'effacent en partant. */
    private fun drawStreaks(canvas: Canvas) {
        paint.style = Paint.Style.STROKE
        listOf(0f, HALF).forEach { offset ->
            val phase = if (moving) (travelled / STREAK_PERIOD + offset) % 1f else STILL_PHASE + offset / 2
            val zoom = ZOOM_START + ZOOM_RANGE * phase
            val fade = if (moving) sin(phase * Math.PI).toFloat() else STILL_FADE
            canvas.save()
            canvas.scale(zoom, zoom, VANISH_X, VANISH_Y)
            streaks.forEachIndexed { index, streak ->
                if ((index % 2 == 0) == (offset == 0f)) {
                    paint.color = ColorUtils.setAlphaComponent(
                        streakColors[index % streakColors.size],
                        (streak.alpha * fade * OPAQUE).toInt(),
                    )
                    paint.strokeWidth = streak.width
                    canvas.drawLine(streak.x0, streak.y0, streak.x1, streak.y1, paint)
                }
            }
            canvas.restore()
        }
    }

    /** Voiture vue de l'arrière : carrosserie claire, lunette sombre, feux rouges. */
    private fun drawCar(canvas: Canvas) {
        val bob = if (moving) sin(travelled / DASH * BOB_RATE) * BOB else 0f
        canvas.save()
        canvas.translate(CAR_X, CAR_Y + bob)
        paint.style = Paint.Style.FILL
        paint.color = ColorUtils.setAlphaComponent(context.themeColor(R.attr.veraBackground), SHADOW_ALPHA)
        canvas.drawOval(SHADOW, paint)
        paint.color = context.themeColor(R.attr.veraBackground)
        canvas.drawRoundRect(WHEEL_LEFT, WHEEL_RADIUS, WHEEL_RADIUS, paint)
        canvas.drawRoundRect(WHEEL_RIGHT, WHEEL_RADIUS, WHEEL_RADIUS, paint)
        paint.color = context.themeColor(R.attr.veraText)
        canvas.drawPath(BODY, paint)
        paint.color = context.themeColor(R.attr.veraOutline)
        canvas.drawPath(WINDOW, paint)
        paint.color = context.themeColor(R.attr.veraDanger)
        canvas.drawRoundRect(LIGHTS, LIGHTS_RADIUS, LIGHTS_RADIUS, paint)
        paint.color = context.themeColor(R.attr.veraTextSecondary)
        canvas.drawRect(PLATE, paint)
        canvas.restore()
    }

    private data class Streak(
        val x0: Float,
        val y0: Float,
        val x1: Float,
        val y1: Float,
        val width: Float,
        val alpha: Float,
    ) {
        companion object {
            fun random(random: Random): Streak {
                val side = if (random.nextBoolean()) 1 else -1
                val angle = Math.toRadians(random.nextDouble(MIN_ANGLE, MAX_ANGLE))
                val length = random.nextDouble(MIN_LENGTH, MAX_LENGTH)
                val x0 = VANISH_X + side * random.nextDouble(NEAR_MIN, NEAR_MAX).toFloat()
                val y0 = VANISH_Y + random.nextDouble(-NEAR_MIN * ABOVE, NEAR_MIN).toFloat()
                return Streak(
                    x0,
                    y0,
                    x0 + side * (length * cos(angle)).toFloat(),
                    y0 + (length * sin(angle) * SLANT).toFloat(),
                    random.nextDouble(THIN, THICK).toFloat(),
                    random.nextDouble(FAINT, BRIGHT).toFloat(),
                )
            }
        }
    }

    private companion object {
        const val WIDTH = 700f
        const val HEIGHT = 470f
        const val HORIZON = 170f
        const val VANISH_X = 350f
        const val VANISH_Y = 150f
        const val ROAD_TOP_LEFT = 318f
        const val ROAD_TOP_RIGHT = 382f
        const val ROAD_BOTTOM_LEFT = 40f
        const val ROAD_BOTTOM_RIGHT = 660f
        const val LANE_TOP_LEFT = 341f
        const val LANE_TOP_RIGHT = 359f
        const val LANE_BOTTOM_LEFT = 246f
        const val LANE_BOTTOM_RIGHT = 454f
        const val EDGE = 7f
        const val EDGE_ALPHA = 230
        const val LANE = 6f
        const val DASH = 34f
        const val GAP = 54f
        const val CAR_X = 268f
        const val CAR_Y = 300f
        const val BOB = 2f
        const val BOB_RATE = 0.8f
        const val SHADOW_ALPHA = 140
        const val STREAKS = 44
        const val SEED = 7919
        const val HALF = 0.5f
        const val STREAK_PERIOD = 1300f
        const val STILL_PHASE = 0.3f
        const val STILL_FADE = 0.3f
        const val ZOOM_START = 0.85f
        const val ZOOM_RANGE = 0.65f
        const val OPAQUE = 255
        const val UNITS_PER_KMH = 4f
        const val FRAME_MS = 33L
        const val MS_PER_S = 1000f
        const val MIN_ANGLE = 8.0
        const val MAX_ANGLE = 34.0
        const val MIN_LENGTH = 160.0
        const val MAX_LENGTH = 320.0
        const val NEAR_MIN = 30.0
        const val NEAR_MAX = 80.0
        const val SLANT = 0.55
        const val ABOVE = 0.33
        const val THIN = 1.5
        const val THICK = 3.5
        const val FAINT = 0.4
        const val BRIGHT = 0.9
        const val WHEEL_RADIUS = 6f
        const val LIGHTS_RADIUS = 4.5f
        val SHADOW = RectF(-6f, 102f, 170f, 122f)
        val WHEEL_LEFT = RectF(12f, 84f, 42f, 110f)
        val WHEEL_RIGHT = RectF(122f, 84f, 152f, 110f)
        val LIGHTS = RectF(14f, 58f, 150f, 67f)
        val PLATE = RectF(60f, 76f, 104f, 88f)
        val BODY = Path().apply {
            moveTo(30f, 30f)
            quadTo(40f, 6f, 82f, 4f)
            quadTo(124f, 6f, 134f, 30f)
            lineTo(152f, 48f)
            quadTo(162f, 56f, 162f, 70f)
            lineTo(160f, 96f)
            quadTo(158f, 104f, 148f, 104f)
            lineTo(16f, 104f)
            quadTo(6f, 104f, 4f, 96f)
            lineTo(2f, 70f)
            quadTo(2f, 56f, 12f, 48f)
            close()
        }
        val WINDOW = Path().apply {
            moveTo(40f, 30f)
            quadTo(48f, 14f, 82f, 12f)
            quadTo(116f, 14f, 124f, 30f)
            lineTo(130f, 44f)
            lineTo(34f, 44f)
            close()
        }
    }
}
