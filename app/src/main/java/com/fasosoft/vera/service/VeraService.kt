package com.fasosoft.vera.service

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.SoundPolicy
import com.fasosoft.vera.core.support.VeraSound
import com.fasosoft.vera.core.voice.AndroidTtsSpeechOutput
import com.fasosoft.vera.core.voice.SpeechOutput
import com.fasosoft.vera.core.voice.VoiceStatus
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.data.followup.flush
import com.fasosoft.vera.data.followup.setOdometer
import com.fasosoft.vera.device.SyuToolkit
import com.fasosoft.vera.feature.assistant.Assistant
import com.fasosoft.vera.feature.assistant.AssistantContext
import com.fasosoft.vera.feature.assistant.AssistantReply
import com.fasosoft.vera.feature.assistant.pro.EcoDriving
import com.fasosoft.vera.feature.assistant.pro.HealthScore
import com.fasosoft.vera.feature.assistant.pro.ProSpeech
import com.fasosoft.vera.feature.assistant.trip.TalkSpeech
import com.fasosoft.vera.feature.assistant.trip.TripCompanion
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.followup.FollowUpSpeech
import com.fasosoft.vera.feature.followup.nextDriver
import com.fasosoft.vera.feature.greeting.GreetingBuilder
import com.fasosoft.vera.feature.greeting.GreetingPhrases
import com.fasosoft.vera.feature.greeting.GreetingPolicy
import com.fasosoft.vera.feature.obd.ObdSpeech
import com.fasosoft.vera.feature.speed.SpeedSettings
import com.fasosoft.vera.launcher.LauncherReturn
import com.fasosoft.vera.launcher.VoiceApps
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.listening.VoiceRecognition
import com.fasosoft.vera.support.Backups
import com.fasosoft.vera.support.BluetoothInbox
import com.fasosoft.vera.support.DiagnosticLog
import com.fasosoft.vera.ui.DayNight
import com.fasosoft.vera.ui.VeraTheme
import com.fasosoft.vera.ui.VoiceScreens
import com.fasosoft.vera.vehicle.Garages
import com.fasosoft.vera.vehicle.VehicleState
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Service permanent de Vera.
 *
 * - F01 à F03 : salue au démarrage de l'appareil et au réveil de l'écran, selon [GreetingPolicy].
 * - F13 : suit la vitesse GPS et dit l'alerte de dépassement ([SpeedAlertController]).
 * - F04 à F07 : écoute le mot de réveil et les commandes ([VoiceSession]) et y répond ([Assistant]).
 * - F08, F09 : fait avancer le compteur estimé ([OdometerTracker]) et rappelle entretiens et échéances.
 * - F11 : lit le moteur par le boîtier OBD-II ([ObdMonitor]) ; F12 : compagnon de route ([TripCompanion]).
 */
class VeraService : Service() {
    private lateinit var preferences: VeraPreferences
    private lateinit var tts: AndroidTtsSpeechOutput
    private lateinit var voice: RememberingSpeech

    /** v0.24 : ordre et mesure du démarrage ; le mot de réveil attend la salutation. */
    private lateinit var startup: Startup
    private val wakeWordWanted: Boolean get() = preferences.wakeWordEnabled && startup.wakeAllowed
    private lateinit var gps: GpsSpeedSource
    private lateinit var speedAlerts: SpeedAlertController
    private lateinit var voiceSession: VoiceSession
    private lateinit var cues: ListeningCues
    private lateinit var sounds: VeraSounds
    private lateinit var signals: SignalledSpeech
    private lateinit var fuelAlerts: FuelAlerts
    private lateinit var obd: ObdMonitor
    private val trip = TripCompanion()
    private val eco = EcoDriving()
    private val pro by lazy { ProSpeech.french() }
    private val talk by lazy { TalkSpeech.french() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val policy = GreetingPolicy()
    private val greetings by lazy { GreetingBuilder(GreetingPhrases.loadFrench()) }
    private val assistant by lazy { Assistant.french() }
    private val followUpSpeech by lazy { FollowUpSpeech.french() }
    private val voiceApps by lazy { VoiceApps(this, assistant.launcher) }
    private var voiceStatus = VoiceStatus.STARTING

    /** Android 11 et plus : le micro n'est permis au service qu'après une ouverture de l'appli. */
    private var openedFromScreen = false

    private val screenOnReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> greetIfDue()
                // v0.29 : contact coupé, le trajet en cours va au carnet sans attendre
                Intent.ACTION_SCREEN_OFF -> scope.launch { endTripNow(trip) }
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
        signals = SignalledSpeech(voice, sounds)
        voiceSession = VoiceSession(
            this,
            onWake = ::openListeningScreen,
            onCommand = ::handleCommand,
            onAsleep = { voice.speak(getString(R.string.conversation_asleep)) },
            sounds = sounds,
        )
        // v0.16 : l'orbe bat à chaque mot ; voix plus douce la nuit si demandé
        tts.connect(voiceSession::onSpeakingChanged)
        cues = ListeningCues(this, sounds)
        speedAlerts = SpeedAlertController(signals) { VeraState.speedSettings.value }
        gps = GpsSpeedSource(this, OdometerTracker(VeraState.followUp, trip, eco, speedAlerts))
        val obdSpeech = ObdSpeech.french()
        fuelAlerts = FuelAlerts(signals, obdSpeech)
        obd = ObdMonitor(this, scope, obdSpeech, voice, signals.output(VeraSound.VEHICLE_PROBLEM)) { readings ->
            readings.speedKmh?.let { speedAlerts.onObdSpeed(it, SystemClock.elapsedRealtime()) }
            eco.onRpm(readings.rpm)
            // v0.17 : carburant bas
            fuelAlerts.onLevel(readings.fuelLevelPercent)
        }
        startTripCompanion()
        scope.autoBackups(this, BACKUP_CHECK_MS)
        ContextCompat.registerReceiver(this, screenOnReceiver, SCREEN_EVENTS, ContextCompat.RECEIVER_NOT_EXPORTED)
        // v0.33 : service de l'autoradio FYT (son, radio, source, téléphone)
        SyuToolkit.connect(this)
        scope.launch { VeraState.audioChannel.collect { tts.channel = it } }
        scope.launch { VoiceTuningState.current.collect(tts::tune) }
        // Lanceur (ADR 0014) : retour à l'accueil après 30 s d'arrêt sur une autre appli, si demandé
        scope.launch { LauncherReturn.watch(this@VeraService) }
        scope.launch {
            var previous: SpeedSettings? = null
            VeraState.speedSettings.collect { settings ->
                speedAlerts.onSettingsChanged(previous, settings)
                previous = settings
            }
        }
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
        scope.launch(Dispatchers.Default) { VoiceRecognition.appPhrases = voiceApps.grammar() }
        speedAlerts.onGpsStarted(gps.start(), gps.isProviderEnabled())
        voiceSession.configure(wakeWordWanted, microphoneForService())
        obd.configure(preferences.obdEnabled, preferences.obdTarget)
        when (intent?.action) {
            ACTION_GREET_NOW -> greet()
            ACTION_LISTEN -> {
                voice.stop()
                voiceSession.startCommand()
            }
            ACTION_CANCEL_LISTENING -> voiceSession.endConversation()
            ACTION_TEST_VOICE -> testVoice()
            // v0.39 : bouton « Arrête de parler » ou touche voix pendant que Vera parle
            ACTION_HUSH -> voice.stop().also { DiagnosticLog.info(Area.VOIX, "Voix : coupée par le conducteur") }
            ACTION_SAY -> intent.getStringExtra(EXTRA_TEXT)?.let(voice::speak)
            ACTION_OBD -> intent.getStringExtra(EXTRA_REQUEST)
                ?.let { name -> ObdMonitor.Request.entries.firstOrNull { it.name == name } }
                ?.let(obd::request)
            ACTION_SET_WAKE_WORD -> Unit
            else -> greetIfDue()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        voiceSession.release()
        gps.stop()
        obd.stop()
        VeraState.followUp.flush()
        unregisterReceiver(screenOnReceiver)
        sounds.release()
        tts.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun greetIfDue() {
        if (policy.shouldGreet(preferences.lastGreeting, Instant.now())) greet()
    }

    /**
     * Salutation, suivie des rappels d'entretien et d'échéances du jour (au plus deux) et, à la
     * première salutation du jour, du score de santé du véhicule (F22).
     */
    private fun greet() {
        preferences.lastGreeting = Instant.now()
        val now = LocalDateTime.now()
        // v0.24 : la salutation part tout de suite, les rappels suivent dès qu'ils sont lus
        voice.speak(greetings.spoken(Garages.firstName, now))
        scope.launch {
            val snapshot = VeraState.followUp.snapshot.filterNotNull().first()
            val reminders = followUpSpeech.reminders(snapshot.followUp, now.toLocalDate(), snapshot.remindedOn)
            val health = if (preferences.lastHealthDay != now.toLocalDate()) {
                preferences.lastHealthDay = now.toLocalDate()
                val report = HealthScore.compute(snapshot.followUp, VeraState.obd.value.snapshot, now.toLocalDate())
                DiagnosticLog.info(Area.SUIVI, "Score de santé : ${report.score}")
                pro.health(report)
            } else {
                null
            }
            val text = listOfNotNull(reminders.text, health).joinToString(" ")
            // v0.16 : le carillon annonce un rappel d'entretien ou d'échéance
            when {
                reminders.text != null -> signals.say(VeraSound.REMINDER, text)
                text.isNotEmpty() -> voice.speak(text)
            }
            if (reminders.ids.isNotEmpty()) {
                DiagnosticLog.info(
                    Area.SUIVI,
                    "Rappels dits : ${reminders.ids.joinToString()}",
                )
            }
            VeraState.followUp.markReminded(reminders.ids, now.toLocalDate())
        }
    }

    /** F12 : propose une pause après deux heures de route et salue la fin du trajet ; F28 : jour et nuit. */
    private fun startTripCompanion() = scope.launch {
        while (true) {
            delay(TRIP_TICK_MS)
            // F28 : passage au thème de jour ou de nuit au lever et au coucher du soleil
            DayNight.refresh(this@VeraService)
            val speed = VeraState.speed.value.speedKmh?.toDouble()
            val now = SystemClock.elapsedRealtime()
            val event = trip.onTick(now, speed, SoundPolicy.isNight(LocalTime.now().hour))
            val before = VeraState.tripState.value
            VeraState.tripState.value = trip.progress(now)?.let { TripState(it.minutes, it.km, obd.tripLitersSoFar) }
            // v0.19 : carnet de trajets
            trip.takeEnded()?.let { recordTrip(it, before) }
            event?.let { ended ->
                // F23 : conseil d'éco-conduite à l'arrivée
                val tip = (ended as? TripCompanion.Event.Arrived)?.let { pro.ecoTip(eco.take()) }
                val text = listOfNotNull(talk.event(ended, Garages.firstName), tip).joinToString(" ")
                if (ended is TripCompanion.Event.Break) signals.say(VeraSound.REMINDER, text) else voice.speak(text)
            }
        }
    }

    /** F14 à la voix : thème nommé, ou le suivant dans la liste. */
    private fun setTheme(themeId: String) {
        val current = VeraState.theme.value
        val target = VeraTheme.entries.firstOrNull { it.name.equals(themeId, ignoreCase = true) }
            ?: VeraTheme.entries[(current.ordinal + 1) % VeraTheme.entries.size]
        VeraState.updateTheme(target)
        voice.speak(getString(R.string.theme_spoken, getString(target.label)))
    }

    /** Bip puis phrase de test : le bip passe même si le moteur vocal est en panne. */
    private fun testVoice() {
        voice.stop()
        cues.beep()
        voice.speak(getString(R.string.audio_test_phrase), SpeechOutput.Priority.URGENT)
    }

    private fun handleCommand(heard: String) {
        val context = AssistantContext(
            now = LocalDateTime.now(),
            firstName = Garages.firstName,
            speedKmh = VeraState.speed.value.speedKmh,
            speedSettings = VeraState.speedSettings.value,
            lastSpoken = voice.lastSpoken,
            followUp = VeraState.followUp.snapshot.value?.followUp ?: FollowUp(),
            obd = VeraState.obd.value.snapshot,
            garage = Garages.garage.value,
            eco = eco.current.takeIf { trip.inProgress },
            trips = VeraState.followUp.trips.value,
            screen = VoiceScreens.screen.value,
            tankLiters = VehicleState.vehicle.value?.tankLiters,
        )
        val reply = assistant.respond(heard, context)
        // v0.17 : « ouvre ZLink » ne correspond à aucune demande connue, mais à une appli installée
        val opened = if (reply.understood) null else voiceApps.openNamed(heard)
        val final = opened?.let { AssistantReply(it) } ?: reply
        ConversationState.replied(final.text)
        if (final.understood) perform(final) else final.text?.let { signals.say(VeraSound.NOT_UNDERSTOOD, it) }
    }

    private fun perform(reply: AssistantReply) {
        when (val action = reply.action) {
            AssistantReply.Action.Stop -> voice.stop()
            // Après l'écoute en cours : Vera prend congé, puis le micro se ferme
            AssistantReply.Action.EndConversation -> {
                Handler(Looper.getMainLooper()).post { voiceSession.endConversation() }
                reply.text?.let(voice::speak)
            }
            // Un nouveau profil est confirmé à voix haute par SpeedAlertController
            is AssistantReply.Action.SetSpeedProfile ->
                if (VeraState.speedSettings.value.activeProfileId != action.profileId) {
                    VeraState.updateSpeedSettings { it.withActiveProfile(action.profileId) }
                } else {
                    reply.text?.let(voice::speak)
                }
            is AssistantReply.Action.RecordMaintenance -> {
                VeraState.followUp.recordDone(action.taskId, action.km, action.date)
                reply.text?.let(voice::speak)
            }
            is AssistantReply.Action.SetTheme -> setTheme(action.themeId)
            is AssistantReply.Action.SetOdometer -> {
                VeraState.followUp.setOdometer(action.km, LocalDate.now())
                reply.text?.let(voice::speak)
            }
            AssistantReply.Action.NextDriver, AssistantReply.Action.NextVehicle -> {
                Garages.update { if (action == AssistantReply.Action.NextDriver) it.nextDriver() else it.nextVehicle() }
                reply.text?.let(voice::speak)
            }
            // v0.17, v0.33 : applis, musique et réglages de l'autoradio ; la phrase est connue après coup
            is AssistantReply.Action.OpenApp, is AssistantReply.Action.Media, is AssistantReply.Action.Device,
            is AssistantReply.Action.Phone, is AssistantReply.Action.Navigate,
            ->
                voiceApps.perform(action)?.let {
                    ConversationState.replied(it)
                    voice.speak(it)
                }
            // v0.27, v0.28 : écrans, réglages, échéances et pleins à la voix, puis la confirmation
            is AssistantReply.Action.OpenScreen, is AssistantReply.Action.ChangeSetting,
            is AssistantReply.Action.SetDeadline, is AssistantReply.Action.AddFuel,
            is AssistantReply.Action.SetTripPurpose, is AssistantReply.Action.Share, AssistantReply.Action.None,
            -> {
                applyVoiceAction(this, action, scope) { voice.speak(it) }
                reply.text?.let(voice::speak)
            }
        }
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
        private const val EXTRA_TEXT = "text"
        private const val ACTION_OBD = "com.fasosoft.vera.action.OBD"
        private const val EXTRA_REQUEST = "request"
        private const val TRIP_TICK_MS = 15_000L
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

        private fun send(context: Context, action: String?, extras: Intent.() -> Unit = {}) {
            val intent = Intent(context, VeraService::class.java).setAction(action).putExtra(EXTRA_FROM_SCREEN, true)
            intent.extras()
            ContextCompat.startForegroundService(context, intent)
        }
    }
}

/**
 * F30 : sauvegarde du jour sur la clé ou la carte déjà branchée, vérifiée toutes les [periodMs] ;
 * v0.30 : fichiers reçus par Bluetooth (mise à jour, sauvegarde), vérifiés chaque minute.
 */
private fun CoroutineScope.autoBackups(context: Context, periodMs: Long) {
    launch {
        while (true) {
            Backups.autoIfDue(context)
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
