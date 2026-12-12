package com.fasosoft.vera.mobile.ui

import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.motion.Motion

/**
 * Barre du bas (Accueil, Suivi, Carburant, Trajets, Réglages) : l'onglet choisi passe en cyan,
 * son icône grandit un peu, et la pastille glisse jusqu'à lui (320 ms, courbe des maquettes).
 */
class TabBar @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : FrameLayout(context, attrs) {
    private val pill = View(context).apply { setBackgroundResource(R.drawable.bg_pill) }
    private val row = LinearLayout(context)
    private val items = Tab.entries.map { item(it) }
    private var selected = Tab.HOME
    var onSelect: (Tab) -> Unit = {}

    init {
        setBackgroundResource(R.drawable.bg_nav)
        setPadding(dp(SIDE), 0, dp(SIDE), dp(BOTTOM))
        addView(pill, LayoutParams(0, dp(PILL_HEIGHT)).apply { topMargin = dp(PILL_TOP) })
        items.forEach { row.addView(it, LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)) }
        addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        paint(animate = false)
    }

    fun select(tab: Tab, animate: Boolean = true) {
        selected = tab
        paint(animate)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        // Après la mise en page en cours : une largeur changée pendant celle-ci serait ignorée
        post {
            pill.layoutParams = pill.layoutParams.apply { width = slot() - 2 * dp(PILL_INSET) }
            pill.translationX = pillX()
        }
    }

    private fun slot() = (width - paddingLeft - paddingRight) / Tab.entries.size

    private fun pillX() = (selected.ordinal * slot() + dp(PILL_INSET)).toFloat()

    private fun paint(animate: Boolean) {
        val duration = if (animate) Motion.ms(context, Motion.PILL_MS) else 0L
        pill.animate().translationX(pillX()).setDuration(duration).setInterpolator(Motion.curve).start()
        items.forEachIndexed { index, view ->
            val active = index == selected.ordinal
            val color = ContextCompat.getColor(context, if (active) R.color.vm_accent else R.color.vm_text_secondary)
            val icon = view.getChildAt(0) as ImageView
            val label = view.getChildAt(1) as TextView
            icon.setColorFilter(color)
            label.setTextColor(color)
            label.typeface = ResourcesCompat.getFont(context, if (active) R.font.inter_600 else R.font.inter_500)
            val scale = if (active) ACTIVE_SCALE else 1f
            icon.animate().scaleX(scale).scaleY(scale).setDuration(duration).setInterpolator(Motion.curve).start()
            view.isSelected = active
        }
    }

    private fun item(tab: Tab): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        isClickable = true
        contentDescription = context.getString(tab.label)
        addView(ImageView(context).apply { setImageResource(tab.icon) }, LinearLayout.LayoutParams(dp(ICON), dp(ICON)))
        addView(
            TextView(context).apply {
                setText(tab.label)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, LABEL_SP)
                importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            },
            LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(GAP)
            },
        )
        setOnClickListener { if (tab != selected) onSelect(tab) }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val SIDE = 8
        const val BOTTOM = 6
        const val PILL_TOP = 8
        const val PILL_HEIGHT = 32
        const val PILL_INSET = 12
        const val ICON = 24
        const val GAP = 4
        const val LABEL_SP = 12f
        const val ACTIVE_SCALE = 1.12f
    }
}
