package com.fasosoft.vera.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.fasosoft.vera.MainActivity
import com.fasosoft.vera.R
import com.fasosoft.vera.core.voice.VoiceStatus

/** Notification permanente du service de premier plan, qui indique l'état de la voix. */
object VeraNotifications {
    const val ID = 1
    private const val CHANNEL_ID = "vera"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel),
            NotificationManager.IMPORTANCE_LOW,
        )
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun build(context: Context, status: VoiceStatus): Notification {
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_vera)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(context.getString(status.label()))
            .setContentIntent(openApp)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    fun update(context: Context, status: VoiceStatus) {
        context.getSystemService(NotificationManager::class.java).notify(ID, build(context, status))
    }
}

/** Texte affiché pour chaque état de la voix. */
fun VoiceStatus.label(): Int = when (this) {
    VoiceStatus.STARTING -> R.string.voice_starting
    VoiceStatus.READY -> R.string.voice_ready
    VoiceStatus.MISSING_FRENCH_VOICE -> R.string.voice_missing_french
    VoiceStatus.NO_ENGINE -> R.string.voice_no_engine
}
