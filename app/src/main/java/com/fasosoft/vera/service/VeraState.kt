package com.fasosoft.vera.service

import android.content.Context
import com.fasosoft.vera.core.voice.AudioChannel
import com.fasosoft.vera.core.voice.VoiceStatus
import com.fasosoft.vera.data.SpeedSettingsStore
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.data.followup.FollowUpRepository
import com.fasosoft.vera.feature.assistant.trip.TripReport
import com.fasosoft.vera.feature.assistant.wake.WakeSensitivity
import com.fasosoft.vera.feature.obd.EngineReadings
import com.fasosoft.vera.feature.obd.ObdSnapshot
import com.fasosoft.vera.feature.obd.Readiness
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings
import com.fasosoft.vera.ui.VeraTheme
import com.fasosoft.vera.vehicle.Garages
import com.fasosoft.vera.vehicle.VehicleState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** État de la liaison avec le boîtier OBD-II. */
enum class ObdStatus { OFF, NOT_CONFIGURED, NO_PERMISSION, CONNECTING, CONNECTED, NO_CAR, UNREACHABLE }

/** Capteurs suivis en courbe sur l'écran Moteur. */
enum class Sensor { RPM, COOLANT, BATTERY, LOAD, CONSUMPTION, INTAKE, FUEL_LEVEL, AMBIENT }

/** Moteur tel qu'il s'affiche sur l'écran Moteur et sert aux réponses de Vera. */
data class ObdUiState(
    val status: ObdStatus = ObdStatus.OFF,
    val snapshot: ObdSnapshot = ObdSnapshot(),
    val pendingCodes: List<String>? = null,
    val readingVehicle: Boolean = false,
    /** Derniers relevés de chaque capteur, du plus ancien au plus récent (courbes). */
    val history: Map<Sensor, List<Double>> = emptyMap(),
    /** Tests antipollution (PID 01 01). */
    val readiness: List<Readiness> = emptyList(),
) {
    /** Ajoute un relevé ; garde les [HISTORY] derniers par capteur. */
    fun withReadings(readings: EngineReadings): ObdUiState {
        val values = mapOf(
            Sensor.RPM to readings.rpm?.toDouble(),
            Sensor.COOLANT to readings.coolantC?.toDouble(),
            Sensor.BATTERY to readings.voltage,
            Sensor.LOAD to readings.loadPercent?.toDouble(),
            Sensor.CONSUMPTION to readings.instantL100,
            Sensor.INTAKE to readings.intakeC?.toDouble(),
            Sensor.FUEL_LEVEL to readings.fuelLevelPercent?.toDouble(),
            Sensor.AMBIENT to readings.ambientC?.toDouble(),
        )
        val next = history.toMutableMap()
        values.forEach { (sensor, value) ->
            if (value != null) next[sensor] = (history[sensor].orEmpty() + value).takeLast(HISTORY)
        }
        return copy(snapshot = snapshot.copy(connected = true, readings = readings), history = next)
    }

    companion object {
        const val HISTORY = 24
    }
}

/** Trajet en cours, pour l'accueil : durée, distance et litres mesurés par l'OBD. */
data class TripState(val minutes: Int, val km: Double, val liters: Double?)

/** État du GPS tel qu'il s'affiche sur l'accueil. */
enum class GpsStatus { NO_PERMISSION, DISABLED, SEARCHING, OK }

/** Vitesse en direct ; [alerting] est vrai pendant un dépassement signalé. */
data class LiveSpeed(
    val gps: GpsStatus = GpsStatus.SEARCHING,
    val speedKmh: Int? = null,
    val alerting: Boolean = false,
    /** Vitesse lue par l'OBD quand le GPS ne capte pas (F25). */
    val fromObd: Boolean = false,
)

/** Étapes d'une écoute de commande, affichées par l'écran « Vera écoute ». */
sealed interface ListeningState {
    data object Idle : ListeningState

    data object Preparing : ListeningState

    data class Listening(val partial: String = "") : ListeningState

    data class Heard(val text: String) : ListeningState

    data object Nothing : ListeningState

    data object Error : ListeningState

    data object NeedsMicrophone : ListeningState
}

/** État partagé entre le service et les écrans. Initialisé par [com.fasosoft.vera.VeraApplication]. */
object VeraState {
    private val voiceStatus = MutableStateFlow(VoiceStatus.STARTING)
    private val live = MutableStateFlow(LiveSpeed())
    private val listeningState = MutableStateFlow<ListeningState>(ListeningState.Idle)
    private val wakeListening = MutableStateFlow(false)
    private val engine = MutableStateFlow<String?>(null)
    private val obdState = MutableStateFlow(ObdUiState())

    /** Écrit par le service à chaque pas du compagnon de route. */
    internal val tripState = MutableStateFlow<TripState?>(null)

    /** v0.55 : bilan du dernier trajet, en mémoire seulement. */
    internal val lastTripState = MutableStateFlow<TripReport?>(null)
    private lateinit var preferences: VeraPreferences
    private lateinit var channel: MutableStateFlow<AudioChannel>
    private lateinit var sensitivity: MutableStateFlow<WakeSensitivity>
    private lateinit var themeState: MutableStateFlow<VeraTheme>

    /** Suivi de la voiture : entretiens, échéances, compteur (v0.5). */
    lateinit var followUp: FollowUpRepository
        private set
    private lateinit var store: SpeedSettingsStore
    private lateinit var settings: MutableStateFlow<SpeedSettings>

    val voice: StateFlow<VoiceStatus> = voiceStatus.asStateFlow()
    val speed: StateFlow<LiveSpeed> = live.asStateFlow()
    val listening: StateFlow<ListeningState> = listeningState.asStateFlow()

    /** Vrai quand le micro attend le mot de réveil « Vera ». */
    val wakeWordActive: StateFlow<Boolean> = wakeListening.asStateFlow()
    val speedSettings: StateFlow<SpeedSettings> get() = settings.asStateFlow()

    /** Canal audio de la voix de Vera. */
    val audioChannel: StateFlow<AudioChannel> get() = channel.asStateFlow()

    /** Thème choisi (ADR 0008) ; les écrans ouverts se redessinent quand il change. */
    val theme: StateFlow<VeraTheme> get() = themeState.asStateFlow()

    /** Sensibilité du mot de réveil. */
    val wakeSensitivity: StateFlow<WakeSensitivity> get() = sensitivity.asStateFlow()

    /** Liaison OBD-II et dernières mesures du moteur (v0.7). */
    val obd: StateFlow<ObdUiState> = obdState.asStateFlow()

    /** Trajet en cours (F12, F26), `null` à l'arrêt. */
    val trip: StateFlow<TripState?> = tripState.asStateFlow()

    /** v0.55 : bilan du dernier trajet terminé (écran de bilan, ligne de trajet de l'accueil). */
    val lastTrip: StateFlow<TripReport?> = lastTripState.asStateFlow()

    /** Paquet du moteur de synthèse vocale utilisé, une fois démarré. */
    val voiceEngine: StateFlow<String?> = engine.asStateFlow()

    fun init(context: Context) {
        if (::settings.isInitialized) return
        preferences = VeraPreferences(context)
        val garage = Garages.init(context, preferences.legacyFirstName)
        val phrases = SpeedPhrases.loadFrench()
        store = SpeedSettingsStore(context, garage.activeDriverId)
        channel = MutableStateFlow(preferences.audioChannel)
        sensitivity = MutableStateFlow(preferences.wakeSensitivity)
        themeState = MutableStateFlow(preferences.theme)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        followUp = FollowUpRepository(context, scope, garage.activeVehicleId)
        settings = MutableStateFlow(store.load(phrases))
        VehicleState.init(context, garage.activeVehicleId)
        // F19 : chaque conducteur a ses propres seuils de vitesse
        scope.launch {
            Garages.garage.map { it.activeDriverId }.distinctUntilChanged().drop(1).collect { driverId ->
                store = SpeedSettingsStore(context, driverId)
                settings.value = store.load(phrases)
            }
        }
    }

    /** Modifie les réglages de vitesse, les enregistre et prévient le service et les écrans. */
    fun updateSpeedSettings(transform: (SpeedSettings) -> SpeedSettings) {
        val next = transform(settings.value)
        if (next == settings.value) return
        store.save(next)
        settings.value = next
    }

    /** Change le canal de la voix, l'enregistre et prévient le service. */
    fun updateAudioChannel(value: AudioChannel) {
        StateLog.audioChannel(value)
        preferences.audioChannel = value
        channel.value = value
    }

    /** Change de thème, depuis l'écran « Apparence » ou à la voix. */
    fun updateTheme(value: VeraTheme) {
        preferences.theme = value
        themeState.value = value
    }

    fun updateWakeSensitivity(value: WakeSensitivity) {
        preferences.wakeSensitivity = value
        sensitivity.value = value
    }

    @Synchronized
    internal fun updateObd(transform: (ObdUiState) -> ObdUiState) {
        val before = obdState.value
        val after = transform(before)
        obdState.value = after
        if (after.status != before.status) StateLog.obdStatus(after.status)
        if (after.snapshot.codes != before.snapshot.codes) StateLog.obdCodes(after.snapshot.codes)
    }

    /** État de la voix et paquet du moteur de synthèse utilisé. */
    internal fun updateVoice(status: VoiceStatus, engineName: String?) {
        engine.value = engineName
        if (status != voiceStatus.value) StateLog.voice(status, engineName)
        voiceStatus.value = status
    }

    internal fun updateSpeed(value: LiveSpeed) {
        if (value.gps != live.value.gps) StateLog.gps(value.gps)
        live.value = value
    }

    internal fun updateListening(value: ListeningState) {
        if (value != listeningState.value) StateLog.listening(value)
        listeningState.value = value
    }

    internal fun updateWakeWordActive(value: Boolean) {
        wakeListening.value = value
    }
}
