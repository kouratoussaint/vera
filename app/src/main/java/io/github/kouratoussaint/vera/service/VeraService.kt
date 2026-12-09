package io.github.kouratoussaint.vera.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import io.github.kouratoussaint.vera.MainActivity
import io.github.kouratoussaint.vera.R
import io.github.kouratoussaint.vera.core.voice.AndroidTtsSpeechOutput
import io.github.kouratoussaint.vera.core.voice.VoiceStatus
import io.github.kouratoussaint.vera.data.VeraPreferences
import io.github.kouratoussaint.vera.feature.greeting.GreetingBuilder
import io.github.kouratoussaint.vera.feature.greeting.GreetingPhrases
import io.github.kouratoussaint.vera.feature.greeting.GreetingPolicy
import java.time.Instant
import java.time.LocalDateTime

/**
 * Service permanent de Vera (F01 à F03).
 *
 * Il salue au démarrage de l'appareil et au réveil de l'écran (contact remis sur un autoradio
 * qui se met en veille), en respectant le délai de [GreetingPolicy].
 */
class VeraService : Service() {
    private lateinit var preferences: VeraPreferences
    private lateinit var speech: AndroidTtsSpeechOutput
    private val policy = GreetingPolicy()
    private val greetings by lazy { GreetingBuilder(GreetingPhrases.loadFrench()) }

    private val screenOnReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_ON) greetIfDue()
        }
    }

    override fun onCreate() {
        super.onCreate()
        preferences = VeraPreferences(this)
        createChannel()
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(VoiceStatus.STARTING), foregroundType())
        speech = AndroidTtsSpeechOutput(this) { status ->
            VeraState.updateVoice(status)
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(status))
        }
        ContextCompat.registerReceiver(
            this,
            screenOnReceiver,
            IntentFilter(Intent.ACTION_SCREEN_ON),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_GREET_NOW) greet() else greetIfDue()
        return START_STICKY
    }

    override fun onDestroy() {
        unregisterReceiver(screenOnReceiver)
        speech.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun greetIfDue() {
        if (policy.shouldGreet(preferences.lastGreeting, Instant.now())) greet()
    }

    private fun greet() {
        preferences.lastGreeting = Instant.now()
        speech.speak(greetings.spoken(preferences.firstName, LocalDateTime.now()))
    }

    private fun foregroundType(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
    } else {
        0
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel),
            NotificationManager.IMPORTANCE_LOW,
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun notification(status: VoiceStatus): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_vera)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(status.label()))
            .setContentIntent(openApp)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "vera"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_GREET_NOW = "io.github.kouratoussaint.vera.action.GREET_NOW"

        /** Démarre le service ; avec [greetNow], Vera salue tout de suite, sans tenir compte du délai. */
        fun start(context: Context, greetNow: Boolean = false) {
            val intent = Intent(context, VeraService::class.java)
            if (greetNow) intent.action = ACTION_GREET_NOW
            ContextCompat.startForegroundService(context, intent)
        }
    }
}

/** Texte affiché pour chaque état de la voix. */
fun VoiceStatus.label(): Int = when (this) {
    VoiceStatus.STARTING -> R.string.voice_starting
    VoiceStatus.READY -> R.string.voice_ready
    VoiceStatus.MISSING_FRENCH_VOICE -> R.string.voice_missing_french
    VoiceStatus.NO_ENGINE -> R.string.voice_no_engine
}
