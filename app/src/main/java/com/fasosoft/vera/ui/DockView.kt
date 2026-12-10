package com.fasosoft.vera.ui

import android.animation.ObjectAnimator
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.fasosoft.vera.MainActivity
import com.fasosoft.vera.R
import com.fasosoft.vera.followup.FollowUpActivity
import com.fasosoft.vera.fuel.FuelActivity
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.obd.EngineActivity
import com.fasosoft.vera.speed.SpeedSettingsActivity

/**
 * Barre du bas des maquettes, à la place de la barre latérale. Les destinations sont les mêmes
 * dans les trois thèmes ; seul le dessin change, choisi par `?attr/veraDockStyle` :
 *
 * - tuiles : icône au-dessus du libellé, « Parler » plein (Aurore) ;
 * - barre : filet en haut, « Parler » plein à gauche, destination active soulignée (Carbone) ;
 * - pilules : destination active en sable, « Parler » en terracotta (Harmattan). Sur l'accueil
 *   Harmattan, « Parler à Vera » est dans le grand bloc : la barre ne le répète pas.
 */
class DockView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    LinearLayout(context, attrs) {

    enum class Destination(@StringRes val label: Int, @DrawableRes val icon: Int) {
        TALK(R.string.dock_talk, R.drawable.ic_m_mic),
        HOME(R.string.nav_home, R.drawable.ic_m_home),
        SPEED(R.string.nav_speed, R.drawable.ic_m_gauge),
        FOLLOW_UP(R.string.nav_follow_up, R.drawable.ic_m_calendar),
        FUEL(R.string.nav_fuel, R.drawable.ic_m_fuel),
        ENGINE(R.string.nav_engine, R.drawable.ic_m_activity),
        SETTINGS(R.string.nav_settings, R.drawable.ic_m_sliders),
    }

    private val style = context.themeInt(R.attr.veraDockStyle)

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        if (isInEditMode) build(Destination.HOME, withTalk = true) {}
    }

    /** Construit la barre ; [withTalk] faux quand l'écran affiche déjà « Parler à Vera ». */
    fun bind(activity: Activity, current: Destination?, withTalk: Boolean = true) =
        build(current, withTalk) { target -> go(activity, target) }

    private fun build(current: Destination?, withTalk: Boolean, onClick: (Destination) -> Unit) {
        removeAllViews()
        if (style == STYLE_BAR) {
            background = topRule()
            setPadding(0, context.dp(BAR_TOP_PADDING).toInt(), 0, 0)
        }
        Destination.entries.filter { it != Destination.TALK || withTalk }.forEachIndexed { index, destination ->
            val item = item(destination, destination == current)
            item.setOnClickListener { onClick(destination) }
            val width = if (style == STYLE_BAR &&
                destination == Destination.TALK
            ) {
                context.dp(BAR_TALK_WIDTH).toInt()
            } else {
                0
            }
            val params = LayoutParams(width, LayoutParams.MATCH_PARENT, if (width == 0) 1f else 0f)
            if (index > 0) params.marginStart = context.dp(gap()).toInt()
            addView(item, params)
        }
    }

    private fun item(destination: Destination, active: Boolean): LinearLayout {
        val talk = destination == Destination.TALK
        val (fill, stroke, fg) = colors(talk, active)
        val radius = context.themeDimension(R.attr.veraRadiusDock)
        return LinearLayout(context).apply {
            orientation = if (style == STYLE_TILES) VERTICAL else HORIZONTAL
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            Motion.pressable(this)
            contentDescription = context.getString(destination.label)
            minimumHeight = context.dp(MIN_TOUCH).toInt()
            background = if (style == STYLE_BAR && !talk) {
                underline(if (active) context.themeColor(R.attr.veraAccent) else Color.TRANSPARENT, radius)
            } else {
                context.panel(fill, radius, stroke, touchable = true)
            }
            // v0.16 : le repère de la page active apparaît en 200 ms à l'arrivée sur la page
            if (active && Motion.allowed()) {
                ObjectAnimator.ofInt(background, "alpha", 0, OPAQUE).setDuration(Motion.FADE_MS).start()
            }
            val iconSize = context.dp(iconSize(talk)).toInt()
            addView(
                ImageView(context).apply {
                    setImageResource(destination.icon)
                    imageTintList = ColorStateList.valueOf(fg)
                    importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
                },
                LayoutParams(iconSize, iconSize),
            )
            addView(
                TextView(context).apply {
                    setText(destination.label)
                    style(
                        labelSize(talk),
                        if (talk &&
                            style != STYLE_TILES
                        ) {
                            R.attr.veraFontStrong
                        } else {
                            R.attr.veraFontMedium
                        },
                    )
                    setTextColor(fg)
                    importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
                },
                LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                    if (style ==
                        STYLE_TILES
                    ) {
                        topMargin = context.dp(TILE_GAP).toInt()
                    } else {
                        marginStart =
                            context.dp(ROW_GAP).toInt()
                    }
                },
            )
        }
    }

    /** Fond, bordure et texte d'une destination selon le style de la barre. */
    private fun colors(talk: Boolean, active: Boolean): Triple<Int, Int?, Int> {
        val c = context
        return when {
            talk -> Triple(c.themeColor(R.attr.veraAccent), null, c.themeColor(R.attr.veraOnAccent))
            style == STYLE_PILLS && active ->
                Triple(
                    c.themeColor(R.attr.veraNavActive),
                    c.themeColor(R.attr.veraPanelStroke),
                    c.themeColor(R.attr.veraOnNavActive),
                )
            style == STYLE_PILLS ->
                Triple(
                    c.themeColor(R.attr.veraPanel),
                    c.themeColor(R.attr.veraPanelStroke),
                    c.themeColor(R.attr.veraTextSoft),
                )
            style == STYLE_BAR ->
                Triple(Color.TRANSPARENT, null, c.themeColor(if (active) R.attr.veraText else R.attr.veraTextSecondary))
            active -> Triple(
                c.themeColor(R.attr.veraChip),
                c.themeColor(R.attr.veraAccent),
                c.themeColor(R.attr.veraAccentLight),
            )
            else -> Triple(
                c.themeColor(R.attr.veraChip),
                c.themeColor(R.attr.veraPanelStroke),
                c.themeColor(R.attr.veraText),
            )
        }
    }

    /** Filet de 3 dp sous la destination active (Carbone). */
    private fun underline(color: Int, radius: Float): LayerDrawable {
        val base = context.panel(Color.TRANSPARENT, radius, touchable = true)
        val line = GradientDrawable().apply { setColor(color) }
        return LayerDrawable(arrayOf(base, line)).apply {
            setLayerGravity(1, Gravity.BOTTOM or Gravity.FILL_HORIZONTAL)
            setLayerHeight(1, context.dp(UNDERLINE).toInt())
        }
    }

    private fun topRule(): LayerDrawable {
        val line = GradientDrawable().apply { setColor(context.themeColor(R.attr.veraDivider)) }
        return LayerDrawable(arrayOf(line)).apply {
            setLayerGravity(0, Gravity.TOP or Gravity.FILL_HORIZONTAL)
            setLayerHeight(0, context.dp(1f).toInt().coerceAtLeast(1))
        }
    }

    private fun gap() = when (style) {
        STYLE_TILES -> TILES_GAP
        STYLE_BAR -> BAR_GAP
        else -> PILLS_GAP
    }

    private fun iconSize(talk: Boolean) = when {
        style == STYLE_TILES -> ICON_TILES
        style == STYLE_BAR && talk -> ICON_TILES
        style == STYLE_BAR -> ICON_BAR
        else -> ICON_PILLS
    }

    private fun labelSize(talk: Boolean) = when {
        style == STYLE_TILES -> LABEL_TILES
        talk -> LABEL_TALK
        else -> LABEL_ROW
    }

    private fun go(activity: Activity, target: Destination) {
        if (target == Destination.TALK) {
            ListeningActivity.open(activity)
            return
        }
        val screen = when (target) {
            Destination.HOME -> MainActivity::class.java
            Destination.SPEED -> SpeedSettingsActivity::class.java
            Destination.FOLLOW_UP -> FollowUpActivity::class.java
            Destination.FUEL -> FuelActivity::class.java
            Destination.ENGINE -> EngineActivity::class.java
            else -> SettingsActivity::class.java
        }
        if (activity.javaClass == screen) return
        activity.startActivity(Intent(activity, screen).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
    }

    private companion object {
        const val STYLE_TILES = 0
        const val OPAQUE = 255
        const val STYLE_BAR = 1
        const val STYLE_PILLS = 2
        const val MIN_TOUCH = 64f
        const val TILES_GAP = 14f
        const val BAR_GAP = 10f
        const val PILLS_GAP = 12f
        const val BAR_TALK_WIDTH = 200f
        const val BAR_TOP_PADDING = 12f
        const val UNDERLINE = 3f
        const val TILE_GAP = 6f
        const val ROW_GAP = 10f
        const val ICON_TILES = 32f
        const val ICON_BAR = 30f
        const val ICON_PILLS = 28f
        const val LABEL_TILES = 16f
        const val LABEL_TALK = 19f
        const val LABEL_ROW = 17f
    }
}
