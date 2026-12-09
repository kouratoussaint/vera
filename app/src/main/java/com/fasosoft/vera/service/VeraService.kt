package com.fasosoft.vera.service

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.fasosoft.vera.core.voice.AndroidTtsSpeechOutput
import com.fasosoft.vera.core.voice.VoiceStatus
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.feature.assistant.Assistant
import com.fasosoft.vera.feature.assistant.AssistantContext
import com.fasosoft.vera.feature.assistant.AssistantReply
import com.fasosoft.vera.feature.greeting.GreetingBuilder
import com.fasosoft.vera.feature.greeting.GreetingPhrases
import com.fasosoft.vera.feature.greeting.GreetingPolicy
import com.fasosoft.vera.feature.speed.SpeedSettings
import java.time.Instant
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Service permanent de Vera.
 *
 * - F01 à F03 : salue au démarrage de l'appareil et au réveil de l'écran, selon [GreetingPolicy].
 * - F13 : suit la vitesse GPS et dit l'alerte de dépassement ([SpeedAlertController]).
 * - F05 : exécute les commandes vocales reconnues par l'écran d'écoute ([Assistant]).
 */
class VeraService : Service() {
    private lateinit var preferences: VeraPreferences
    private lateinit var tts: AndroidTtsSpeechOutput
    private lateinit var voice: RememberingSpeech
    private lateinit var gps: GpsSpeedSource
    private lateinit var speedAlerts: SpeedAlertController
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val policy = GreetingPolicy()
    private val greetings by lazy { GreetingBuilder(GreetingPhrases.loadFrench()) }
    private val assistant by lazy { Assistant.french() }
    private var voiceStatus = VoiceStatus.STARTING

    private val screenOnReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_ON) greetIfDue()
        }
    }

    override fun onCreate() {
        super.onCreate()
        preferences = VeraPreferences(this)
        VeraNotifications.createChannel(this)
        goForeground()
        tts = AndroidTtsSpeechOutput(this) { status ->
            voiceStatus = status
            VeraState.updateVoice(status)
            VeraNotifications.update(this, status)
        }
        voice = RememberingSpeech(tts)
        speedAlerts = SpeedAlertController(voice) { VeraState.speedSettings.value }
        gps = GpsSpeedSource(this, speedAlerts)
        ContextCompat.registerReceiver(
            this,
            screenOnReceiver,
            IntentFilter(Intent.ACTION_SCREEN_ON),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        scope.launch {
            var previous: SpeedSettings? = null
            VeraState.speedSettings.collect { settings ->
                speedAlerts.onSettingsChanged(previous, settings)
                previous = settings
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Une autorisation de localisation a pu être accordée depuis le dernier démarrage
        goForeground()
        speedAlerts.onGpsStarted(gps.start(), gps.isProviderEnabled())
        when (intent?.action) {
            ACTION_GREET_NOW -> greet()
            ACTION_COMMAND -> intent.getStringExtra(EXTRA_TEXT)?.let(::handleCommand)
            ACTION_STOP_SPEAKING -> voice.stop()
            else -> greetIfDue()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        gps.stop()
        unregisterReceiver(screenOnReceiver)
        tts.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun greetIfDue() {
        if (policy.shouldGreet(preferences.lastGreeting, Instant.now())) greet()
    }

    private fun greet() {
        preferences.lastGreeting = Instant.now()
        voice.speak(greetings.spoken(preferences.firstName, LocalDateTime.now()))
    }

    private fun handleCommand(heard: String) {
        val settings = VeraState.speedSettings.value
        val context = AssistantContext(
            now = LocalDateTime.now(),
            firstName = preferences.firstName,
            speedKmh = VeraState.speed.value.speedKmh,
            speedSettings = settings,
            lastSpoken = voice.lastSpoken,
        )
        val reply = assistant.respond(heard, context)
        when (val action = reply.action) {
            AssistantReply.Action.Stop -> voice.stop()
            // Un nouveau profil est confirmé à voix haute par SpeedAlertController
            is AssistantReply.Action.SetSpeedProfile ->
                if (settings.activeProfileId != action.profileId) {
                    VeraState.updateSpeedSettings { it.withActiveProfile(action.profileId) }
                } else {
                    reply.text?.let(voice::speak)
                }
            AssistantReply.Action.None -> reply.text?.let(voice::speak)
        }
    }

    private fun goForeground() {
        var types = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && LocationPermissions.hasPrecise(this)) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        }
        ServiceCompat.startForeground(this, VeraNotifications.ID, VeraNotifications.build(this, voiceStatus), types)
    }

    companion object {
        private const val ACTION_GREET_NOW = "com.fasosoft.vera.action.GREET_NOW"
        private const val ACTION_COMMAND = "com.fasosoft.vera.action.COMMAND"
        private const val ACTION_STOP_SPEAKING = "com.fasosoft.vera.action.STOP_SPEAKING"
        private const val EXTRA_TEXT = "text"

        /** Démarre (ou relance) le service ; avec [greetNow], Vera salue tout de suite. */
        fun start(context: Context, greetNow: Boolean = false) {
            val intent = Intent(context, VeraService::class.java)
            if (greetNow) intent.action = ACTION_GREET_NOW
            ContextCompat.startForegroundService(context, intent)
        }

        /** Transmet une phrase reconnue ; Vera répond à voix haute. */
        fun handleCommand(context: Context, heard: String) {
            val intent = Intent(context, VeraService::class.java).setAction(ACTION_COMMAND).putExtra(EXTRA_TEXT, heard)
            ContextCompat.startForegroundService(context, intent)
        }

        /** Coupe la parole de Vera, par exemple avant d'écouter le conducteur. */
        fun stopSpeaking(context: Context) {
            val intent = Intent(context, VeraService::class.java).setAction(ACTION_STOP_SPEAKING)
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
