package com.fasosoft.vera.mobile.ui

import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.motion.Motion

/**
 * Onglets dans l'écran (maquette MobileSuiviOnglets : Entretiens, Papiers, Contrôles) : une
 * pastille cyan glisse sous l'onglet choisi (320 ms), son texte passe en sombre.
 */
class Segments @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : FrameLayout(context, attrs) {
    private val pill = View(context).apply { setBackgroundResource(R.drawable.bg_segment_pill) }
    private val row = LinearLayout(context)
    private var labels: List<TextView> = emptyList()
    var selected = 0
        private set
    var onSelect: (Int) -> Unit = {}

    init {
        setBackgroundResource(R.drawable.bg_segments)
        val inset = dp(INSET)
        setPadding(inset, inset, inset, inset)
        addView(pill, LayoutParams(0, dp(HEIGHT)))
        addView(row, LayoutParams(LayoutParams.MATCH_PARENT, dp(HEIGHT)))
    }

    fun setItems(names: List<String>, chosen: Int) {
        row.removeAllViews()
        selected = chosen
        labels = names.mapIndexed { index, name ->
            TextView(context).apply {
                text = name
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, LABEL_SP)
                typeface = ResourcesCompat.getFont(context, R.font.inter_600)
                isClickable = true
                setOnClickListener { if (index != selected) choose(index) }
            }.also { row.addView(it, LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)) }
        }
        paint(animate = false)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        post {
            pill.layoutParams = pill.layoutParams.apply { width = slot() - dp(GAP) }
            pill.translationX = pillX()
        }
    }

    private fun choose(index: Int) {
        selected = index
        paint(animate = true)
        onSelect(index)
    }

    private fun slot() = if (labels.isEmpty()) 0 else (width - paddingLeft - paddingRight) / labels.size

    private fun pillX() = (selected * slot()).toFloat()

    private fun paint(animate: Boolean) {
        val duration = if (animate) Motion.ms(context, Motion.PILL_MS) else 0L
        pill.animate().translationX(pillX()).setDuration(duration).setInterpolator(Motion.curve).start()
        labels.forEachIndexed { index, label ->
            val color = if (index == selected) R.color.vm_on_accent else R.color.vm_text_soft
            label.setTextColor(ContextCompat.getColor(context, color))
            label.isSelected = index == selected
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val INSET = 4
        const val HEIGHT = 40
        const val GAP = 4
        const val LABEL_SP = 15f
    }
}
