package com.fasosoft.vera.launcher

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.core.graphics.ColorUtils
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.launcher.FreeBlock
import com.fasosoft.vera.feature.launcher.FreeLayout
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.ui.themeFont

/**
 * Un bloc de l'accueil libre (v0.57, thème Synapse) : panneau à coins en équerre ; son contenu
 * garde sa mise en page de départ et suit la taille du bloc (même échelle dans les deux sens).
 * En mode édition, le bloc se glisse, se redimensionne par la poignée du coin bas-droit et se
 * masque par l'œil du coin haut-droit ; le contenu ne reçoit plus les appuis.
 */
class FreeBlockView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    FrameLayout(context, attrs) {
    /** Reçoit les gestes du mode édition. */
    interface Listener {
        /** Bloc glissé ou redimensionné : [done] au lâcher. */
        fun changed(view: FreeBlockView, block: FreeBlock, done: Boolean)

        fun hide(view: FreeBlockView)
    }

    val blockId: String get() = (tag as? String)?.removePrefix(TAG_PREFIX).orEmpty()
    var block: FreeBlock = FreeLayout.START.first()
    var listener: Listener? = null
    var label: String = ""

    var editing: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    /** Position refusée pendant le geste (chevauchement) : liseré orange. */
    var refused: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    private val panel = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val rect = RectF()
    private var gesture = Gesture.NONE
    private var downX = 0f
    private var downY = 0f
    private var startBlock = block

    init {
        setWillNotDraw(false)
        clipChildren = false
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val base = FreeLayout.start(blockId.ifEmpty { block.id })
        val w = MeasureSpec.makeMeasureSpec(context.dp(base.w.toFloat()).toInt(), MeasureSpec.EXACTLY)
        val h = MeasureSpec.makeMeasureSpec(context.dp(base.h.toFloat()).toInt(), MeasureSpec.EXACTLY)
        for (index in 0 until childCount) getChildAt(index).measure(w, h)
        setMeasuredDimension(
            MeasureSpec.getSize(widthMeasureSpec),
            MeasureSpec.getSize(heightMeasureSpec),
        )
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        for (index in 0 until childCount) {
            val child = getChildAt(index)
            child.layout(0, 0, child.measuredWidth, child.measuredHeight)
            val scale = minOf(
                (right - left).toFloat() / child.measuredWidth,
                (bottom - top).toFloat() / child.measuredHeight,
            )
            child.pivotX = 0f
            child.pivotY = 0f
            child.scaleX = scale
            child.scaleY = scale
            child.translationX = (right - left - child.measuredWidth * scale) / 2
            child.translationY = (bottom - top - child.measuredHeight * scale) / 2
        }
    }

    override fun onDraw(canvas: Canvas) {
        val radius = context.dp(RADIUS)
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        panel.color = context.themeColor(R.attr.veraPanel)
        canvas.drawRoundRect(rect, radius, radius, panel)
        line.strokeWidth = context.dp(1f)
        line.pathEffect = null
        line.color = context.themeColor(R.attr.veraPanelStroke)
        rect.inset(line.strokeWidth / 2, line.strokeWidth / 2)
        canvas.drawRoundRect(rect, radius, radius, line)
        corners(canvas)
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        if (editing) EditChrome.draw(this, canvas, panel, line, text)
    }

    /** Coins en équerre, à la couleur d'accent (maquette « Synapse »). */
    private fun corners(canvas: Canvas) {
        val size = context.dp(CORNER)
        line.strokeWidth = context.dp(2f)
        line.color = context.themeColor(R.attr.veraAccent)
        val w = width - line.strokeWidth / 2
        val h = height - line.strokeWidth / 2
        val s = line.strokeWidth / 2
        canvas.drawLine(s, s, size, s, line)
        canvas.drawLine(s, s, s, size, line)
        canvas.drawLine(w - size, h, w, h, line)
        canvas.drawLine(w, h - size, w, h, line)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = editing || super.onInterceptTouchEvent(ev)

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!editing) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> start(event)
            MotionEvent.ACTION_MOVE -> drag(event, false)
            MotionEvent.ACTION_UP -> finish(event)
            MotionEvent.ACTION_CANCEL -> drag(event, true)
        }
        return true
    }

    private fun start(event: MotionEvent) {
        downX = event.rawX
        downY = event.rawY
        startBlock = block
        val handle = context.dp(EditChrome.HANDLE)
        gesture = when {
            event.x > width - handle && event.y < handle -> Gesture.HIDE
            event.x > width - handle && event.y > height - handle -> Gesture.RESIZE
            else -> Gesture.MOVE
        }
        parent?.requestDisallowInterceptTouchEvent(true)
        translationZ = context.dp(LIFT)
    }

    private fun finish(event: MotionEvent) {
        if (gesture == Gesture.HIDE) {
            translationZ = 0f
            gesture = Gesture.NONE
            listener?.hide(this)
            return
        }
        drag(event, true)
    }

    private fun drag(event: MotionEvent, done: Boolean) {
        val unit = context.dp(1f)
        val dx = (event.rawX - downX) / unit
        val dy = (event.rawY - downY) / unit
        val next = when (gesture) {
            Gesture.MOVE -> FreeLayout.moved(startBlock, startBlock.x + dx, startBlock.y + dy)
            Gesture.RESIZE -> FreeLayout.resized(startBlock, startBlock.w + dx, startBlock.h + dy)
            else -> null
        }
        if (done) {
            translationZ = 0f
            gesture = Gesture.NONE
        }
        next?.let { listener?.changed(this, it, done) }
    }

    private enum class Gesture { NONE, MOVE, RESIZE, HIDE }

    companion object {
        const val TAG_PREFIX = "block:"
        private const val RADIUS = 14f
        private const val CORNER = 14f
        private const val LIFT = 12f
    }
}

/** Décor du mode édition : voile, nom du bloc, pointillés, poignée, œil (dessinés par-dessus le contenu). */
internal object EditChrome {
    const val HANDLE = 48f
    private const val VEIL_ALPHA = 150
    private const val NAME_SP = 26f
    private const val DASH = 10f
    private const val RADIUS = 14f
    private const val GRIP_LINES = 3
    private const val INSET = 6f
    private const val EYE = 9f
    private const val EYE_W = 1.4f
    private const val EYE_H = 0.8f
    private const val PUPIL = 0.33f
    private const val BASELINE = 0.33f
    private const val LABEL_PAD = 14f
    private const val LABEL_HEIGHT = 1.7f

    fun draw(view: FreeBlockView, canvas: Canvas, fill: Paint, line: Paint, text: Paint) {
        val context = view.context
        val w = view.width.toFloat()
        val h = view.height.toFloat()
        val accent = context.themeColor(if (view.refused) R.attr.veraWarning else R.attr.veraAccent)
        fill.color = ColorUtils.setAlphaComponent(context.themeColor(R.attr.veraBackground), VEIL_ALPHA)
        canvas.drawRoundRect(0f, 0f, w, h, context.dp(RADIUS), context.dp(RADIUS), fill)
        line.color = accent
        line.strokeWidth = context.dp(2f)
        line.pathEffect = DashPathEffect(floatArrayOf(context.dp(DASH), context.dp(DASH / 2)), 0f)
        canvas.drawRoundRect(1f, 1f, w - 1, h - 1, context.dp(RADIUS), context.dp(RADIUS), line)
        line.pathEffect = null
        val handle = context.dp(HANDLE)
        label(view, canvas, fill, text, w - handle)
        // Poignée de redimensionnement : trois traits en biais dans le coin bas-droit
        for (step in 1..GRIP_LINES) {
            val o = handle * step / (GRIP_LINES + 1)
            canvas.drawLine(w - o, h - context.dp(INSET), w - context.dp(INSET), h - o, line)
        }
        // Œil barré (masquer) dans le coin haut-droit
        val cx = w - handle / 2
        val cy = handle / 2
        val r = context.dp(EYE)
        canvas.drawOval(cx - r * EYE_W, cy - r * EYE_H, cx + r * EYE_W, cy + r * EYE_H, line)
        canvas.drawCircle(cx, cy, r * PUPIL, line)
        canvas.drawLine(cx - r * EYE_W, cy + r, cx + r * EYE_W, cy - r, line)
    }

    /** Nom du bloc au centre, sur une pastille, réduit pour tenir dans un bloc étroit. */
    private fun label(view: FreeBlockView, canvas: Canvas, fill: Paint, text: Paint, room: Float) {
        val context = view.context
        text.typeface = context.themeFont(R.attr.veraFontBrand)
        text.textSize = context.dp(NAME_SP)
        val pad = context.dp(LABEL_PAD)
        val width = text.measureText(view.label)
        if (width + 2 * pad > room) text.textSize *= room / (width + 2 * pad)
        val half = text.measureText(view.label) / 2 + pad
        val cx = view.width / 2f
        val cy = view.height / 2f
        val tall = text.textSize * LABEL_HEIGHT
        fill.color = context.themeColor(R.attr.veraSurface)
        canvas.drawRoundRect(cx - half, cy - tall / 2, cx + half, cy + tall / 2, tall / 2, tall / 2, fill)
        text.color = context.themeColor(R.attr.veraText)
        canvas.drawText(view.label, cx, cy + text.textSize * BASELINE, text)
    }
}
