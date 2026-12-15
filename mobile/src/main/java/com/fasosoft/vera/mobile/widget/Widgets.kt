package com.fasosoft.vera.mobile.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.fasosoft.vera.mobile.MainActivity
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.Due
import com.fasosoft.vera.mobile.data.Urgency
import com.fasosoft.vera.mobile.data.WidgetFacts
import com.fasosoft.vera.mobile.data.Words
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Petit widget (2 × 2) : kilométrage et échéance la plus pressante. */
class SmallWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        Widgets.draw(context, manager, ids, wide = false)
}

/** Widget large (4 × 2) : kilométrage, carburant, consommation, échéance, heure des données. */
class WideWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        Widgets.draw(context, manager, ids, wide = true)
}

/**
 * Dev Vera Mobile, Vera Mobile 0.20 (planche MobileWidgetReservoir) : les widgets de l'écran
 * d'accueil lisent la copie du téléphone ([WidgetFacts]), sans liaison. [refresh] les redessine
 * quand la copie change (synchronisation, Google Drive, « Oublier ») et chaque matin. Les toucher
 * ouvre l'appli.
 */
internal object Widgets {
    fun refresh(context: Context) {
        val app = context.applicationContext
        val manager = AppWidgetManager.getInstance(app) ?: return
        draw(app, manager, manager.getAppWidgetIds(ComponentName(app, SmallWidget::class.java)), wide = false)
        draw(app, manager, manager.getAppWidgetIds(ComponentName(app, WideWidget::class.java)), wide = true)
    }

    fun draw(context: Context, manager: AppWidgetManager, ids: IntArray, wide: Boolean) {
        if (ids.isEmpty()) return
        val views = views(context, WidgetFacts.of(CopyStore.copy(context)), wide)
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    fun views(context: Context, facts: WidgetFacts?, wide: Boolean): RemoteViews {
        val views = RemoteViews(context.packageName, if (wide) R.layout.widget_wide else R.layout.widget_small)
        views.setOnClickPendingIntent(R.id.widgetRoot, open(context))
        if (facts == null) {
            views.setTextViewText(R.id.widgetName, context.getString(R.string.app_name))
            views.setTextViewText(R.id.widgetKm, "—")
            views.setTextViewText(R.id.widgetDue, context.getString(R.string.widget_empty))
            return views
        }
        views.setTextViewText(R.id.widgetName, if (wide) facts.long else facts.short)
        views.setTextViewText(R.id.widgetKm, facts.km?.let { Words.thousands(it) } ?: "—")
        val due = facts.due
        views.setTextViewText(
            R.id.widgetDue,
            due?.let { "${it.name} ${it.text}" } ?: context.getString(R.string.widget_no_due),
        )
        views.setTextColor(R.id.widgetDue, ContextCompat.getColor(context, tone(due, wide)))
        if (wide) {
            views.setTextViewText(R.id.widgetFuel, facts.fuel?.let { "$it %" } ?: "—")
            views.setTextViewText(R.id.widgetPer100, facts.per100?.let { Words.decimal(it) } ?: "—")
            views.setTextViewText(R.id.widgetAge, facts.readAt?.let { age(context, it) }.orEmpty())
        }
        return views
    }

    /** « données de 10:40 » aujourd'hui, sinon « données du 13 déc. ». */
    fun age(context: Context, ms: Long, today: LocalDate = LocalDate.now()): String {
        val time = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
        val day = time.toLocalDate()
        return if (day == today) {
            context.getString(R.string.widget_age_today, CLOCK.format(time))
        } else {
            context.getString(R.string.widget_age_day, Words.dayMonth(day))
        }
    }

    /** Comme l'accueil : dépassée en rouge, proche (ou dans le mois) en ambre. */
    private fun tone(due: Due?, wide: Boolean): Int = when {
        due?.urgency == Urgency.DUE -> R.color.vm_danger_text
        due?.urgency == Urgency.SOON || (due != null && due.rank <= SOON_RANK) -> R.color.vm_warning
        wide -> R.color.vm_text
        else -> R.color.vm_text_secondary
    }

    private fun open(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        REQUEST,
        Intent(context, MainActivity::class.java).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP,
        ),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private const val REQUEST = 20
    private const val SOON_RANK = 30L
    private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")
}
