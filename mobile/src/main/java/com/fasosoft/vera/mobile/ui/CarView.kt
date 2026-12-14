package com.fasosoft.vera.mobile.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.core.graphics.PathParser
import com.fasosoft.vera.mobile.car.CarColor
import com.fasosoft.vera.mobile.car.CarShape
import kotlin.math.cos
import kotlin.math.sin

/**
 * Dev Vera Mobile, Vera Mobile 0.12 : la voiture de l'accueil et de « Ma voiture » (planches
 * MobileVoitureAccueil et MobileVoitureAuto). Dessine l'une des sept silhouettes dans l'une des huit
 * couleurs, sur 320 × 110 mis à l'échelle de la vue ; avec une photo, la photo remplit la vue, coins
 * arrondis, à la place du dessin.
 */
internal class CarView
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private var shape = CarShape.BERLINE
    private var color = CarColor.BLANC
    private var picture: Bitmap? = null
    private var body = Path()
    private var glass = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()

    init {
        car(CarShape.BERLINE, CarColor.BLANC)
    }

    fun car(shape: CarShape, color: CarColor) {
        this.shape = shape
        this.color = color
        picture = null
        body = PathParser.createPathFromPathData(shape.body)
        glass = PathParser.createPathFromPathData(shape.glass)
        invalidate()
    }

    fun photo(bitmap: Bitmap) {
        picture = bitmap
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val shown = picture
        if (shown != null) {
            drawPhoto(canvas, shown)
            return
        }
        val scale = minOf(width / WIDTH, height / HEIGHT)
        canvas.save()
        canvas.translate((width - WIDTH * scale) / 2, (height - HEIGHT * scale) / 2)
        canvas.scale(scale, scale)
        drawCar(canvas)
        canvas.restore()
    }

    private fun drawPhoto(canvas: Canvas, picture: Bitmap) {
        val shader = BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val cover = maxOf(width.toFloat() / picture.width, height.toFloat() / picture.height)
        shader.setLocalMatrix(
            Matrix().apply {
                setScale(cover, cover)
                postTranslate((width - picture.width * cover) / 2, (height - picture.height * cover) / 2)
            },
        )
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = shader
        val radius = PHOTO_CORNER_DP * resources.displayMetrics.density
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, paint)
        paint.shader = null
    }

    private fun drawCar(canvas: Canvas) {
        fill(Color.BLACK, alpha = SHADOW_ALPHA)
        box.set(SHADOW_LEFT, SHADOW_TOP, WIDTH - SHADOW_LEFT, SHADOW_TOP + SHADOW_HEIGHT)
        canvas.drawOval(box, paint)
        body.computeBounds(box, true)
        fill(Color.WHITE)
        paint.shader = LinearGradient(0f, box.top, 0f, box.bottom, color.top, color.bottom, Shader.TileMode.CLAMP)
        canvas.drawPath(body, paint)
        glass.computeBounds(box, true)
        fill(Color.WHITE)
        paint.shader =
            LinearGradient(box.left, box.top, box.right, box.bottom, GLASS_TOP, GLASS_BOTTOM, Shader.TileMode.CLAMP)
        canvas.drawPath(glass, paint)
        paint.shader = null
        stroke(color.stroke, BODY_LINE)
        canvas.drawPath(body, paint)
        stroke(Color.WHITE, 1f, SHINE_ALPHA)
        canvas.drawLine(SHINE_LEFT, SHINE_Y_LEFT, SHINE_RIGHT, SHINE_Y_RIGHT, paint)
        shape.pillar?.let {
            stroke(color.stroke, PILLAR_LINE, PILLAR_ALPHA)
            canvas.drawLine(it, PILLAR_TOP, it, PILLAR_BOTTOM, paint)
        }
        lights(canvas)
        shape.wheels.forEach { wheel(canvas, it) }
    }

    private fun lights(canvas: Canvas) {
        val front = shape.front
        fill(HEADLIGHT)
        box.set(front - HEAD_BACK, HEAD_TOP, front - HEAD_BACK + HEAD_W, HEAD_TOP + HEAD_H)
        canvas.drawRoundRect(box, HEAD_R, HEAD_R, paint)
        fill(GRILLE)
        box.set(front - GRILLE_BACK, GRILLE_TOP, front - GRILLE_BACK + GRILLE_W, GRILLE_TOP + GRILLE_H)
        canvas.drawRoundRect(box, GRILLE_R, GRILLE_R, paint)
        fill(TAIL_LIGHT)
        val rear = shape.rear
        box.set(rear, TAIL_TOP, rear + TAIL_W, TAIL_TOP + TAIL_H)
        canvas.drawRoundRect(box, TAIL_R, TAIL_R, paint)
    }

    private fun wheel(canvas: Canvas, x: Float) {
        val y = shape.hub
        val r = shape.radius
        fill(TYRE)
        canvas.drawCircle(x, y, r, paint)
        stroke(TYRE_EDGE, TYRE_LINE)
        canvas.drawCircle(x, y, r, paint)
        fill(RIM)
        canvas.drawCircle(x, y, r - RIM_INSET, paint)
        stroke(SPOKE, SPOKE_LINE)
        paint.strokeCap = Paint.Cap.ROUND
        repeat(SPOKES) { i ->
            val angle = i * 2 * Math.PI / SPOKES - Math.PI / 2
            val dx = (SPOKE_LENGTH * cos(angle)).toFloat()
            canvas.drawLine(x, y, x + dx, y + (SPOKE_LENGTH * sin(angle)).toFloat(), paint)
        }
        fill(SPOKE)
        canvas.drawCircle(x, y, HUB_RADIUS, paint)
    }

    private fun fill(color: Int, alpha: Float = 1f) {
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.FILL
        paint.color = color
        paint.alpha = (alpha * OPAQUE).toInt()
    }

    private fun stroke(color: Int, width: Float, alpha: Float = 1f) {
        fill(color, alpha)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width
    }

    private companion object {
        const val WIDTH = 320f
        const val HEIGHT = 110f
        const val OPAQUE = 255
        const val PHOTO_CORNER_DP = 18f
        const val SHADOW_ALPHA = 0.45f
        const val SHADOW_LEFT = 10f
        const val SHADOW_TOP = 99f
        const val SHADOW_HEIGHT = 10f
        const val GLASS_TOP = 0xFF1E2B52.toInt()
        const val GLASS_BOTTOM = 0xFF3D5590.toInt()
        const val BODY_LINE = 1.2f
        const val SHINE_ALPHA = 0.35f
        const val SHINE_LEFT = 30f
        const val SHINE_Y_LEFT = 60f
        const val SHINE_RIGHT = 302f
        const val SHINE_Y_RIGHT = 58f
        const val PILLAR_LINE = 1.4f
        const val PILLAR_ALPHA = 0.7f
        const val PILLAR_TOP = 46f
        const val PILLAR_BOTTOM = 78f
        const val HEADLIGHT = 0xFFEAF6FF.toInt()
        const val HEAD_BACK = 13f
        const val HEAD_TOP = 54f
        const val HEAD_W = 11f
        const val HEAD_H = 6f
        const val HEAD_R = 3f
        const val GRILLE = 0xFF1E2640.toInt()
        const val GRILLE_BACK = 8f
        const val GRILLE_TOP = 64f
        const val GRILLE_W = 7f
        const val GRILLE_H = 4f
        const val GRILLE_R = 1.5f
        const val TAIL_LIGHT = 0xFFF87171.toInt()
        const val TAIL_TOP = 55f
        const val TAIL_W = 7f
        const val TAIL_H = 8f
        const val TAIL_R = 2f
        const val TYRE = 0xFF0B1020.toInt()
        const val TYRE_EDGE = 0xFF2A3352.toInt()
        const val TYRE_LINE = 2.5f
        const val RIM = 0xFFAEB8CC.toInt()
        const val RIM_INSET = 7f
        const val SPOKE = 0xFF5B6684.toInt()
        const val SPOKE_LINE = 2f
        const val SPOKES = 5
        const val SPOKE_LENGTH = 9.0
        const val HUB_RADIUS = 3f
    }
}
