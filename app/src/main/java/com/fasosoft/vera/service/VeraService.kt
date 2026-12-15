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
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.voice.AndroidTtsSpeechOutput
import com.fasosoft.vera.core.voice.SpeechOutput
import com.fasosoft.vera.core.voice.VoiceStatus
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.data.followup.flush
import com.fasosoft.vera.device.Autoradio
import com.fasosoft.vera.device.start
import com.fasosoft.vera.launcher.LauncherReturn
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.listening.VoiceRecognition
import com.fasosoft.vera.phone.PhoneServer
import com.fasosoft.vera.support.Backups
import com.fasosoft.vera.support.BluetoothInbox
import com.fasosoft.vera.support.DiagnosticLog
import com.fasosoft.vera.support.DriveBackup
import com.fasosoft.vera.support.OnlineUpdates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Service permanent de Vera. v0.41 : il relie quatre parties et reçoit les demandes des écrans.
 *
 * - Voix : synthèse ([AndroidTtsSpeechOutput]), écoute du mot de réveil et des commandes
 *   ([VoiceSession]) et réponses ([CommandRouter]).
 * - Conduite : vitesse et alerte, OBD-II, compagnon de route et carnet ([Driving]).
 * - Autoradio : service FYT par [Autoradio] (son, radio, téléphone, appels annoncés).
 * - Rappels : salutation, entretiens, échéances et score de santé ([Greeter]).
 */
class VeraService : Service() {
    private lateinit var preferences: VeraPreferences
    private lateinit var tts: AndroidTtsSpeechOutput
    private lateinit var voice: RememberingSpeech

    /** v0.24 : ordre et mesure du démarrage ; le mot de réveil attend la salutation. */
    private lateinit var startup: Startup
    private val wakeWordWanted: Boolean get() = preferences.wakeWordEnabled && startup.wakeAllowed
    private lateinit var voiceSession: VoiceSession
    private lateinit var cues: ListeningCues
    private lateinit var sounds: VeraSounds
    private lateinit var driving: Driving
    private lateinit var alertOverlay: AlertOverlay
    private lateinit var greeter: Greeter
    private lateinit var commands: CommandRouter
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var voiceStatus = VoiceStatus.STARTING

    /** Android 11 et plus : le micro n'est permis au service qu'après une ouverture de l'appli. */
    private var openedFromScreen = false

    private val screenOnReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> greeter.greetIfDue()
                // v0.29 : contact coupé, le trajet en cours va au carnet sans attendre
                Intent.ACTION_SCREEN_OFF -> scope.launch { driving.endTripNow() }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        preferences = VeraPreferences(this)
        VeraNotifications.createChannel(this)
        goForeground()
        tts = AndroidTtsSpeechOutput(this) { status ->
            voiceStatus = status
            VeraState.updateVoice(status, tts.engineName)
            VeraNotifications.update(this, status)
            if (status == VoiceStatus.READY) VoiceTuningState.publishVoices(tts.frenchVoices())
        }
        voice = RememberingSpeech(tts)
        startup = Startup(scope) { voiceSession.configure(wakeWordWanted, microphoneForService()) }.also { it.begin() }
        sounds = VeraSounds(this)
        val signals = SignalledSpeech(voice, sounds)
        driving = Driving(this, scope, voice, signals).also { it.start() }
        // v0.67 : bandeau « Ralentis » par-dessus les autres applis
        alertOverlay = AlertOverlay(this, scope).also { it.start() }
        greeter = Greeter(this, preferences, scope, voice, signals)
        commands = CommandRouter(this, scope, voice, signals, driving) { voiceSession.endConversation() }
        voiceSession = VoiceSession(
            this,
            onWake = ::openListeningScreen,
            onCommand = commands::handle,
            onAsleep = { voice.speak(getString(R.string.conversation_asleep)) },
            sounds = sounds,
            // v0.42 (essai) : « stop » pendant que Vera parle
            onInterrupt = { voice.stop() },
        )
        // v0.16 : l'orbe bat à chaque mot ; voix plus douce la nuit si demandé
        // v0.79 : voix 5 crans au-dessus du volume de lecture pendant qu'elle parle
        tts.connect { speaking ->
            voiceSession.onSpeakingChanged(speaking)
            VoiceVolume.speaking(this, speaking)
        }
        cues = ListeningCues(this, sounds)
        scope.autoBackups(this, BACKUP_CHECK_MS)
        // v0.46 : une recherche de mise à jour par jour, seulement si internet est autorisé
        OnlineUpdates.daily(this, scope)
        ContextCompat.registerReceiver(this, screenOnReceiver, SCREEN_EVENTS, ContextCompat.RECEIVER_NOT_EXPORTED)
        // v0.33, v0.41 : autoradio FYT (son, radio, source, téléphone)
        Autoradio.current.start(this)
        // v0.67 : Vera Mobile (lot M0), écoute en Bluetooth seulement si un téléphone est associé
        PhoneServer.start(this)
        scope.launch { VeraState.audioChannel.collect { tts.channel = it } }
        scope.launch { VoiceTuningState.current.collect(tts::tune) }
        // Lanceur (ADR 0014) : retour à l'accueil après 30 s d'arrêt sur une autre appli, si demandé
        scope.launch { LauncherReturn.watch(this@VeraService) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.getBooleanExtra(EXTRA_FROM_SCREEN, false) == true) openedFromScreen = true
        if (intent?.action == ACTION_SET_WAKE_WORD) {
            preferences.wakeWordEnabled = intent.getBooleanExtra(EXTRA_ENABLED, false)
        }
        // Une autorisation (localisation, micro) a pu être accordée depuis le dernier démarrage
        goForeground()
        // Un réglage de la voix vient peut-être de changer : il vaut pour la phrase de test
        tts.tune(VoiceTuningState.current.value)
        // v0.17 : noms des applis de l'autoradio pour « ouvre <nom> » (liste gardée 5 min)
        scope.launch(Dispatchers.Default) { VoiceRecognition.appPhrases = commands.voiceApps.grammar() }
        driving.refresh(preferences.obdEnabled, preferences.obdTarget)
        voiceSession.configure(wakeWordWanted, microphoneForService())
        when (intent?.action) {
            ACTION_GREET_NOW -> greeter.greet()
            ACTION_LISTEN -> {
                voice.stop()
                voiceSession.startCommand()
            }
            ACTION_CANCEL_LISTENING -> voiceSession.endConversation()
            ACTION_TEST_VOICE -> testVoice()
            ACTION_SET_WAKE_WORD -> Unit
            null -> greeter.greetIfDue()
            else -> request(intent)
        }
        return START_STICKY
    }

    /** Demandes d'un écran : parler, se taire, suggestion, essai du signal, codes défaut. */
    private fun request(intent: Intent) {
        val text = intent.getStringExtra(EXTRA_TEXT)
        when (intent.action) {
            // v0.39 : bouton « Arrête de parler » ou touche voix pendant que Vera parle
            ACTION_HUSH -> voice.stop().also { DiagnosticLog.info(Area.VOIX, "Voix : coupée par le conducteur") }
            ACTION_SAY -> text?.let(voice::speak)
            // v0.44 : suggestion touchée à l'écran d'écoute ; « Essayer le signal » de l'écran Vitesse
            ACTION_SUGGEST -> text?.let(voiceSession::suggested)
            ACTION_TRY_ALERT -> driving.tryAlert()
            ACTION_OBD -> intent.getStringExtra(EXTRA_REQUEST)
                ?.let { name -> ObdMonitor.Request.entries.firstOrNull { it.name == name } }
                ?.let(driving.obd::request)
            else -> greeter.greetIfDue()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        voiceSession.release()
        driving.stop()
        alertOverlay.stop()
        VeraState.followUp.flush()
        unregisterReceiver(screenOnReceiver)
        sounds.release()
        tts.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /** Bip puis phrase de test : le bip passe même si le moteur vocal est en panne. */
    private fun testVoice() {
        voice.stop()
        cues.beep()
        voice.speak(getString(R.string.audio_test_phrase), SpeechOutput.Priority.URGENT)
    }

    /** Ouvre l'écran d'écoute après « Vera » (Android peut l'empêcher si l'appli est en arrière-plan). */
    private fun openListeningScreen() {
        startActivity(Intent(this, ListeningActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun microphoneForService(): Boolean =
        MicrophonePermission.granted(this) && (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || openedFromScreen)

    private fun goForeground() {
        var types = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && LocationPermissions.hasPrecise(this)) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && preferences.wakeWordEnabled && microphoneForService()) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        }
        ServiceCompat.startForeground(this, VeraNotifications.ID, VeraNotifications.build(this, voiceStatus), types)
    }

    companion object {
        private const val ACTION_GREET_NOW = "com.fasosoft.vera.action.GREET_NOW"
        private const val ACTION_LISTEN = "com.fasosoft.vera.action.LISTEN"
        private const val ACTION_CANCEL_LISTENING = "com.fasosoft.vera.action.CANCEL_LISTENING"
        private const val ACTION_SET_WAKE_WORD = "com.fasosoft.vera.action.SET_WAKE_WORD"
        private const val ACTION_TEST_VOICE = "com.fasosoft.vera.action.TEST_VOICE"
        private const val ACTION_SAY = "com.fasosoft.vera.action.SAY"
        private const val ACTION_HUSH = "com.fasosoft.vera.action.HUSH"
        internal const val ACTION_SUGGEST = "com.fasosoft.vera.action.SUGGEST"
        internal const val ACTION_TRY_ALERT = "com.fasosoft.vera.action.TRY_ALERT"
        internal const val EXTRA_TEXT = "text"
        private const val ACTION_OBD = "com.fasosoft.vera.action.OBD"
        private const val EXTRA_REQUEST = "request"
        private const val BACKUP_CHECK_MS = 60 * 60_000L
        private const val EXTRA_FROM_SCREEN = "from_screen"
        private const val EXTRA_ENABLED = "enabled"

        /** Démarre (ou relance) le service depuis un écran de l'appli. */
        fun start(context: Context) = send(context, null)

        /** Écoute une commande (bouton « Parler à Vera », commande au volant). */
        fun listen(context: Context) = send(context, ACTION_LISTEN)

        fun cancelListening(context: Context) = send(context, ACTION_CANCEL_LISTENING)

        /** Relit ou efface les codes défaut par le boîtier OBD-II. */
        fun obdRequest(context: Context, request: ObdMonitor.Request) = send(context, ACTION_OBD) {
            putExtra(EXTRA_REQUEST, request.name)
        }

        /** Fait dire une phrase de test sur le canal audio choisi. */
        fun testVoice(context: Context) = send(context, ACTION_TEST_VOICE)

        /** Fait dire une phrase par Vera (explication d'un code défaut depuis l'écran Moteur). */
        fun say(context: Context, text: String) = send(context, ACTION_SAY) { putExtra(EXTRA_TEXT, text) }

        /** v0.39 : Vera se tait tout de suite (phrase en cours et phrases en attente). */
        fun hush(context: Context) = send(context, ACTION_HUSH)

        /** Active ou coupe l'écoute du mot de réveil « Vera ». */
        fun setWakeWord(context: Context, enabled: Boolean) = send(context, ACTION_SET_WAKE_WORD) {
            putExtra(EXTRA_ENABLED, enabled)
        }

        /** Démarrage sans écran : fin du démarrage de l'appareil ou mise à jour de l'appli. */
        fun startInBackground(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, VeraService::class.java))
        }

        internal fun send(context: Context, action: String?, extras: Intent.() -> Unit = {}) {
            val intent = Intent(context, VeraService::class.java).setAction(action).putExtra(EXTRA_FROM_SCREEN, true)
            intent.extras()
            ContextCompat.startForegroundService(context, intent)
        }
    }
}

/** v0.44 : une suggestion touchée à l'écran d'écoute vaut une phrase dite. */
fun VeraService.Companion.suggest(context: Context, text: String) =
    send(context, VeraService.ACTION_SUGGEST) { putExtra(VeraService.EXTRA_TEXT, text) }

/** v0.44 : fait entendre l'alerte de vitesse telle qu'elle sonnera en roulant. */
fun VeraService.Companion.tryAlert(context: Context) = send(context, VeraService.ACTION_TRY_ALERT)

/**
 * F30 : sauvegarde du jour sur la clé ou la carte déjà branchée, vérifiée toutes les [periodMs] ;
 * v0.30 : fichiers reçus par Bluetooth (mise à jour, sauvegarde), vérifiés chaque minute.
 */
private fun CoroutineScope.autoBackups(context: Context, periodMs: Long) {
    launch {
        while (true) {
            Backups.autoIfDue(context)
            // v0.47 : et sur Google Drive, si internet est autorisé et Drive relié
            DriveBackup.autoIfDue(context)
            delay(periodMs)
        }
    }
    launch {
        while (true) {
            withContext(Dispatchers.IO) { runCatching { BluetoothInbox.check(context) } }
            delay(INBOX_CHECK_MS)
        }
    }
}

private const val INBOX_CHECK_MS = 60_000L

/** Écran allumé (salutation) et éteint (fin du trajet en cours, v0.29). */
private val SCREEN_EVENTS = IntentFilter().apply {
    addAction(Intent.ACTION_SCREEN_ON)
    addAction(Intent.ACTION_SCREEN_OFF)
}
