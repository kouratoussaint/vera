package com.fasosoft.vera.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Checkable
import com.fasosoft.vera.R
import com.fasosoft.vera.ui.themeColor

/**
 * Interrupteur des maquettes (« Personnaliser l'accueil ») : piste de 64 × 36 dp et bouton rond
 * de 28 dp. Zone tactile agrandie par la ligne qui le porte.
 */
class ToggleView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    View(context, attrs),
    Checkable {
    private val track = Paint(Paint.ANTI_ALIAS_FLAG)
    private val knob = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.themeColor(R.attr.veraText) }
    private val rect = RectF()
    private var checked = false

    var onChange: ((Boolean) -> Unit)? = null

    init {
        isClickable = true
        isFocusable = true
        setOnClickListener {
            toggle()
            onChange?.invoke(checked)
        }
    }

    override fun isChecked() = checked

    override fun setChecked(value: Boolean) {
        if (checked == value) return
        checked = value
        invalidate()
    }

    override fun toggle() {
        isChecked = !checked
    }

    override fun onDraw(canvas: Canvas) {
        val unit = height / DESIGN_HEIGHT
        track.color = if (checked) context.themeColor(R.attr.veraAccent) else context.themeColor(R.attr.veraTick)
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawRoundRect(rect, height / 2f, height / 2f, track)
        val left = (if (checked) KNOB_ON else KNOB_OFF) * unit
        val radius = KNOB / 2 * unit
        canvas.drawCircle(left + radius, height / 2f, radius, knob)
    }

    @Suppress("DEPRECATION") // setChecked(Boolean) reste la seule voie sous Android 8.1
    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.isCheckable = true
        info.isChecked = checked
        info.className = "android.widget.Switch"
    }

    private companion object {
        const val DESIGN_HEIGHT = 36f
        const val KNOB = 28f
        const val KNOB_OFF = 4f
        const val KNOB_ON = 32f
    }
}
