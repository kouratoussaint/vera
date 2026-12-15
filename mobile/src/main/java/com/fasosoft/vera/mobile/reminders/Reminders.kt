package com.fasosoft.vera.mobile.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.AppPrefs
import com.fasosoft.vera.mobile.MainActivity
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.FuelAlerts
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Rappels en notification (lot M3) : une fois par jour vers 9 h (et après chaque synchronisation), la
 * copie de Vera est relue et chaque rappel nouveau ([ReminderRules]) est montré une seule fois.
 * Réglages › Rappels sur ce téléphone les coupe.
 */
internal object Reminders {
    const val CHANNEL = "rappels"
    private const val HOUR = 9
    private const val MAX_KEPT = 300
    private const val REQUEST = 7

    fun run(context: Context) {
        val prefs = AppPrefs(context)
        if (!allowed(context)) return
        val copy = CopyStore.copy(context)
        val today = LocalDate.now()
        val due = if (prefs.reminders) {
            ReminderRules.due(SyncRead.tasks(copy), SyncRead.papers(copy), SyncRead.checks(copy), today)
        } else {
            emptyList()
        }
        val fuel = FuelAlerts.of(SyncRead.fills(copy), today)?.takeIf { prefs.fuelAlert }?.let(ReminderRules::fuel)
        val all = due + listOfNotNull(fuel)
        val fresh = ReminderRules.fresh(all, prefs.reminded)
        if (fresh.isEmpty()) return
        channel(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        fresh.forEach { manager.notify(it.key.hashCode(), notification(context, it)) }
        prefs.reminded = (prefs.reminded + fresh.map { it.key }).toList().takeLast(MAX_KEPT).toSet()
    }

    /** Réveil quotidien vers 9 h (inexact : Android regroupe les réveils pour la batterie). */
    fun schedule(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(HOUR, 0)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        alarms.setInexactRepeating(AlarmManager.RTC_WAKEUP, at, AlarmManager.INTERVAL_DAY, wake(context))
    }

    fun allowed(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

    private fun notification(context: Context, reminder: Reminder) = NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_vm_bell)
        .setContentTitle(reminder.title)
        .setContentText(reminder.text)
        .setStyle(NotificationCompat.BigTextStyle().bigText(reminder.text))
        .setColor(ContextCompat.getColor(context, R.color.vm_accent))
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setAutoCancel(true)
        .setContentIntent(open(context, reminder.tab))
        .build()

    private fun channel(context: Context) {
        val channel =
            NotificationChannel(
                CHANNEL,
                context.getString(R.string.reminders_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            )
        channel.description = context.getString(R.string.reminders_channel_detail)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Ouvre l'appli sur l'onglet du rappel (Suivi, ou Carburant pour l'alerte de consommation). */
    private fun open(context: Context, tab: com.fasosoft.vera.mobile.ui.Tab): PendingIntent = PendingIntent.getActivity(
        context,
        tab.ordinal,
        Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_TAB, tab.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun wake(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST,
        Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
