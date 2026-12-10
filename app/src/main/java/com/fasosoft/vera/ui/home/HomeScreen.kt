package com.fasosoft.vera.ui.home

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import android.text.style.MetricAffectingSpan
import android.view.View
import android.widget.TextView
import androidx.annotation.IdRes
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.followup.Urgency
import com.fasosoft.vera.feature.greeting.GreetingBuilder
import com.fasosoft.vera.ui.Motion
import com.fasosoft.vera.ui.clearState
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.stateColor
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.ui.views.Glow
import com.fasosoft.vera.ui.views.GlowDrawable
import com.fasosoft.vera.ui.views.OrbView
import com.fasosoft.vera.ui.views.WallpaperDrawable
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Vues de l'accueil du thème actif ; un identifiant absent de la mise en page est simplement ignoré. */
class HomeViews(val root: View, val greetings: GreetingBuilder) {
    val context: Context = root.context

    fun text(@IdRes id: Int, value: CharSequence) {
        root.findViewById<TextView>(id)?.text = value
    }

    fun show(@IdRes id: Int, visible: Boolean) {
        root.findViewById<View>(id)?.visibility = if (visible) View.VISIBLE else View.GONE
    }
}

/**
 * Logique unique de l'accueil pour les trois mises en page (Aurore, Carbone, Harmattan), choisies
 * par `?attr/veraHomeLayout`. Chaque bloc est rempli s'il existe dans la mise en page du thème ;
 * un bloc sans donnée est caché, sans laisser de trou.
 */
class HomeScreen(
    root: View,
    greetings: GreetingBuilder,
    onTalk: () -> Unit,
    private val onNotice: (HomeNotice) -> Unit,
) {
    private val views = HomeViews(root, greetings)

    init {
        root.findViewById<View>(R.id.homeOrb)?.setOnClickListener { onTalk() }
        root.findViewById<View>(R.id.homeTalk)?.setOnClickListener { onTalk() }
        root.findViewById<View>(R.id.homeHero)?.clipToOutline = true
        if (root.findViewById<View>(R.id.homeOrb) != null) root.background = auroraBackground(root.context)
        // v0.16 : léger enfoncement à l'appui sur les blocs touchables
        Motion.pressableTree(root)
    }

    /** Vrai si la mise en page porte son propre « Parler à Vera » (Harmattan) : la barre ne le répète pas. */
    val hasTalkButton: Boolean = root.findViewById<View>(R.id.homeTalk) != null

    fun render(ui: HomeUi) = with(views) {
        header(ui, onNotice)
        speed(ui)
        chips(ui)
        trip(ui)
        fuel(ui)
        maintenance(ui)
        deadline(ui)
        engine(ui)
        stats(ui)
        root.findViewById<OrbView>(R.id.homeOrb)?.state = ui.orb
    }
}

internal fun HomeViews.header(ui: HomeUi, onNotice: (HomeNotice) -> Unit) {
    val time = ui.now.format(TIME)
    val date = root.findViewById<TextView>(R.id.homeDate)
    val timeView = root.findViewById<TextView>(R.id.homeTime)
    if (date != null) {
        timeView?.text = time
        date.text = greetings.dateWords(ui.today)
    } else {
        // Carbone : « 16:51 · MER. 9 DÉC. », le point en gris
        val short = ui.now.format(SHORT_DATE).uppercase(Locale.FRENCH)
        timeView?.text = SpannableStringBuilder(time).append(" ")
            .append(
                "·",
                ForegroundColorSpan(context.themeColor(R.attr.veraTextMuted)),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
            .append(" ").append(short)
    }
    text(R.id.homeGreeting, context.getString(R.string.home_greeting, greetings.title(ui.firstName, ui.now)))
    val message = root.findViewById<TextView>(R.id.homeMessage) ?: return
    val notice = ui.notice
    message.text = notice?.let { context.getString(it.text()) } ?: calmMessage(ui)
    message.setOnClickListener(notice?.let { n -> View.OnClickListener { onNotice(n) } })
    message.isClickable = notice != null
    if (notice != null) message.stateColor(R.attr.veraWarning) else message.clearState()
}

private fun HomeViews.calmMessage(ui: HomeUi): String {
    val outside = ui.readings?.ambientC
    val task = ui.maintenance
    return when {
        outside != null && outside >= HOT_C -> context.getString(R.string.home_hot, outside)
        task != null && task.urgency == Urgency.DUE ->
            context.getString(
                R.string.home_maintenance_late,
                task.task.name,
                remaining(task.remainingKm, task.remainingDays),
            )
        task != null && task.urgency == Urgency.SOON ->
            context.getString(
                R.string.home_maintenance_message,
                task.task.name,
                remaining(task.remainingKm, task.remainingDays),
            )
        ui.wakeWord -> context.getString(R.string.home_ready_wake)
        else -> context.getString(R.string.home_ready_touch)
    }
}

private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val SHORT_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH)
private const val HOT_C = 30

/** Police, taille (px) et couleur appliquées d'un coup à une partie de texte. */
/** Police (et taille si donnée) sur une partie du texte ; TypefaceSpan(Typeface) n'existe qu'à partir d'Android 9. */
internal class SpanSet(private val font: Typeface, private val sizePx: Int? = null, private val color: Int? = null) :
    MetricAffectingSpan() {
    override fun updateMeasureState(paint: TextPaint) = apply(paint)

    override fun updateDrawState(paint: TextPaint) {
        apply(paint)
        color?.let { paint.color = it }
    }

    private fun apply(paint: TextPaint) {
        paint.typeface = font
        sizePx?.let { paint.textSize = it.toFloat() }
    }
}

private fun HomeNotice.text(): Int = when (this) {
    HomeNotice.LOCATION_PERMISSION -> R.string.home_notice_location
    HomeNotice.GPS_OFF -> R.string.home_notice_gps
    HomeNotice.FRENCH_VOICE -> R.string.home_notice_voice
    HomeNotice.BACKGROUND_LOCATION -> R.string.home_notice_background
}

/** Fond d'Aurore : deux halos de la maquette (cyan au centre, violet en bas à droite). */
private fun auroraBackground(context: Context): android.graphics.drawable.Drawable =
    // Essai : image de fond sous un fondu, à la place des halos
    WallpaperDrawable.forTheme(context) ?: auroraGlows(context)

private fun auroraGlows(context: Context): android.graphics.drawable.Drawable {
    val glow1 = context.themeColor(R.attr.veraGlow1)
    val glow2 = context.themeColor(R.attr.veraGlow2)
    if (Color.alpha(glow1) == 0 && Color.alpha(glow2) == 0) {
        return android.graphics.drawable.ColorDrawable(context.themeColor(R.attr.veraBackground))
    }
    return GlowDrawable(
        context.themeColor(R.attr.veraBackground),
        listOf(
            Glow(CENTER_X, CENTER_Y, context.dp(CENTER_RX), context.dp(CENTER_RY), glow1),
            Glow(CORNER_X, CORNER_Y, context.dp(CORNER_RX), context.dp(CORNER_RY), glow2),
        ),
    )
}

/** Halos de la maquette Aurore : ellipse 700 × 420 à 50 % 42 %, ellipse 500 × 300 à 85 % 100 %. */
private const val CENTER_X = 0.5f
private const val CENTER_Y = 0.42f
private const val CENTER_RX = 700f
private const val CENTER_RY = 420f
private const val CORNER_X = 0.85f
private const val CORNER_Y = 1f
private const val CORNER_RX = 500f
private const val CORNER_RY = 300f
