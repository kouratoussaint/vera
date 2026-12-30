package com.fasosoft.vera.data

import android.content.Context
import androidx.core.content.edit
import com.fasosoft.vera.core.support.SoundMode
import com.fasosoft.vera.core.support.UpdateChannel
import com.fasosoft.vera.core.support.VoiceTuning
import com.fasosoft.vera.core.voice.AudioChannel
import com.fasosoft.vera.feature.assistant.wake.WakeSensitivity
import com.fasosoft.vera.feature.followup.TripPlaces
import com.fasosoft.vera.feature.followup.TripSort
import com.fasosoft.vera.feature.obd.WifiAddress
import com.fasosoft.vera.service.ObdTarget
import com.fasosoft.vera.service.Sensor
import com.fasosoft.vera.ui.DayNightMode
import com.fasosoft.vera.ui.TextSize
import com.fasosoft.vera.ui.VeraTheme
import com.fasosoft.vera.ui.WallpaperMode
import java.time.Instant
import java.time.LocalDate

/** Réglages simples de Vera, conservés sur l'appareil. */
class VeraPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Prénom saisi avant la v0.12 : il devient celui du premier conducteur du garage (F19). */
    val legacyFirstName: String
        get() = prefs.getString(KEY_FIRST_NAME, "").orEmpty()

    /** Mot de réveil « Vera » : désactivé par défaut, le micro n'écoute qu'après accord du conducteur. */
    var wakeWordEnabled: Boolean
        get() = prefs.getBoolean(KEY_WAKE_WORD, false)
        set(value) = prefs.edit { putBoolean(KEY_WAKE_WORD, value) }

    /** Sensibilité du mot de réveil, réglée depuis l'écran « Son de Vera ». */
    var wakeSensitivity: WakeSensitivity
        get() = WakeSensitivity.fromName(prefs.getString(KEY_WAKE_SENSITIVITY, null))
        set(value) = prefs.edit { putString(KEY_WAKE_SENSITIVITY, value.name) }

    /** Canal audio choisi par le conducteur depuis l'écran « Son de Vera ». */
    var audioChannel: AudioChannel
        get() = AudioChannel.fromName(prefs.getString(KEY_AUDIO_CHANNEL, null))
        set(value) = prefs.edit { putString(KEY_AUDIO_CHANNEL, value.name) }

    /** Apparence choisie depuis l'écran « Apparence » ; Aurore par défaut. */
    var theme: VeraTheme
        get() = VeraTheme.fromName(prefs.getString(KEY_THEME, null))
        set(value) = prefs.edit { putString(KEY_THEME, value.name) }

    /** Lecture OBD-II activée, et boîtier ELM327 choisi (adresse et nom Bluetooth). */
    var obdEnabled: Boolean
        get() = prefs.getBoolean(KEY_OBD_ENABLED, false)
        set(value) = prefs.edit { putBoolean(KEY_OBD_ENABLED, value) }

    var obdAddress: String?
        get() = prefs.getString(KEY_OBD_ADDRESS, null)
        set(value) = prefs.edit { putString(KEY_OBD_ADDRESS, value) }

    var obdName: String?
        get() = prefs.getString(KEY_OBD_NAME, null)
        set(value) = prefs.edit { putString(KEY_OBD_NAME, value) }

    /** Liaison avec le boîtier : `BLUETOOTH` ou `WIFI` (v0.10). */
    var obdTransport: String
        get() = prefs.getString(KEY_OBD_TRANSPORT, TRANSPORT_BLUETOOTH) ?: TRANSPORT_BLUETOOTH
        set(value) = prefs.edit { putString(KEY_OBD_TRANSPORT, value) }

    /** Adresse du boîtier Wi-Fi choisie par le conducteur ; `null` : essayer les adresses courantes. */
    var obdWifi: WifiAddress?
        get() = WifiAddress.parse(prefs.getString(KEY_OBD_HOST, "").orEmpty(), prefs.getInt(KEY_OBD_PORT, 0).toString())
        set(value) = prefs.edit {
            putString(KEY_OBD_HOST, value?.host)
            putInt(KEY_OBD_PORT, value?.port ?: 0)
        }

    /** Boîtier à joindre selon les réglages, ou `null` si aucun n'est choisi. */
    val obdTarget: ObdTarget?
        get() = if (obdTransport == TRANSPORT_WIFI) {
            ObdTarget.Wifi(WifiAddress.candidates(obdWifi))
        } else {
            obdAddress?.let(ObdTarget::Bluetooth)
        }

    /** Mode conduite (F27) : écran simplifié en roulant, activé par défaut. */
    var drivingMode: Boolean
        get() = prefs.getBoolean(KEY_DRIVING_MODE, true)
        set(value) = prefs.edit { putBoolean(KEY_DRIVING_MODE, value) }

    /** Capteurs de l'écran Moteur, dans l'ordre ; par défaut ceux de la maquette puis les autres. */
    var engineSensors: List<Sensor>
        get() = prefs.getString(KEY_ENGINE_SENSORS, null)?.split(',')
            ?.mapNotNull { name -> Sensor.entries.firstOrNull { it.name == name } }
            ?: Sensor.entries
        set(value) = prefs.edit { putString(KEY_ENGINE_SENSORS, value.joinToString(",") { it.name }) }

    /** Écran de veille horloge (F31) : à l'arrêt, après deux minutes sans toucher l'écran. Activé par défaut. */
    var screenSaver: Boolean
        get() = prefs.getBoolean(KEY_SCREEN_SAVER, true)
        set(value) = prefs.edit { putBoolean(KEY_SCREEN_SAVER, value) }

    /** Variante de jour des thèmes (F28) : automatique par défaut. */
    var dayNight: DayNightMode
        get() = DayNightMode.entries.firstOrNull { it.name == prefs.getString(KEY_DAY_NIGHT, null) }
            ?: DayNightMode.AUTO
        set(value) = prefs.edit { putString(KEY_DAY_NIGHT, value.name) }

    /** Assistant de compatibilité (F34) terminé : il ne s'ouvre plus tout seul. */
    var compatibilityDone: Boolean
        get() = prefs.getBoolean(KEY_COMPATIBILITY, false)
        set(value) = prefs.edit { putBoolean(KEY_COMPATIBILITY, value) }

    /**
     * v0.45 : démarrage guidé terminé (ou passé). Qui avait déjà fini l'assistant de
     * compatibilité ne le revoit pas.
     */
    var welcomeDone: Boolean
        get() = prefs.getBoolean(KEY_WELCOME, compatibilityDone)
        set(value) = prefs.edit { putBoolean(KEY_WELCOME, value) }

    /**
     * v0.46 : accès à internet, **coupé par défaut** (décision du porteur). Coupé, Vera ne joint que
     * le boîtier OBD sur son réseau local ; autorisé, seulement les services de `OnlinePolicy`.
     */
    var internetAllowed: Boolean
        get() = prefs.getBoolean(KEY_INTERNET, false)
        set(value) = prefs.edit { putBoolean(KEY_INTERNET, value) }

    /** v0.46 : canal des mises à jour par internet (stable par défaut). */
    var updateChannel: UpdateChannel
        get() = UpdateChannel.entries.firstOrNull { it.name == prefs.getString(KEY_CHANNEL, null) }
            ?: UpdateChannel.STABLE
        set(value) = prefs.edit { putString(KEY_CHANNEL, value.name) }

    /** v0.46 : dernière recherche de mise à jour (instant), et version trouvée, s'il y en a une. */
    var lastUpdateCheck: Long
        get() = prefs.getLong(KEY_UPDATE_CHECK, 0L)
        set(value) = prefs.edit { putLong(KEY_UPDATE_CHECK, value) }

    var availableVersion: String?
        get() = prefs.getString(KEY_AVAILABLE, null)
        set(value) = prefs.edit { putString(KEY_AVAILABLE, value) }

    /** v0.45 : dernière version dont « Quoi de neuf » a été montré ; `null` avant la v0.45. */
    var lastSeenVersion: String?
        get() = prefs.getString(KEY_SEEN_VERSION, null)
        set(value) = prefs.edit { putString(KEY_SEEN_VERSION, value) }

    /** Jour où le score de santé (F22) a été dit : une fois par jour, à la première salutation. */
    var lastHealthDay: LocalDate?
        get() = prefs.getLong(KEY_HEALTH_DAY, NEVER).takeIf { it != NEVER }?.let(LocalDate::ofEpochDay)
        set(value) = prefs.edit { putLong(KEY_HEALTH_DAY, value?.toEpochDay() ?: NEVER) }

    /** v0.56 : jour du dernier contrôle avant départ (pneus, niveaux, feux). */
    var checksDone: LocalDate?
        get() = prefs.getLong(KEY_CHECKS_DONE, NEVER).takeIf { it != NEVER }?.let(LocalDate::ofEpochDay)
        set(value) = prefs.edit { putLong(KEY_CHECKS_DONE, value?.toEpochDay() ?: NEVER) }

    /** v0.56 : jour où Vera a rappelé les contrôles avant départ, une fois par jour au plus. */
    var checksReminded: LocalDate?
        get() = prefs.getLong(KEY_CHECKS_REMINDED, NEVER).takeIf { it != NEVER }?.let(LocalDate::ofEpochDay)
        set(value) = prefs.edit { putLong(KEY_CHECKS_REMINDED, value?.toEpochDay() ?: NEVER) }

    /** v0.62 : positions gardées avec les trajets ; départ et arrivée par défaut (choix du porteur). */
    var tripPlaces: TripPlaces
        get() = TripPlaces.entries.firstOrNull { it.name == prefs.getString(KEY_TRIP_PLACES, null) } ?: TripPlaces.ENDS
        set(value) = prefs.edit { putString(KEY_TRIP_PLACES, value.name) }

    /** v0.60 : points des contrôles signalés « Problème », rappelés à chaque salutation jusqu'à réglage. */
    var checksProblems: List<String>
        get() = prefs.getString(KEY_CHECKS_PROBLEMS, null)?.split(LIST_SEPARATOR)?.filter { it.isNotBlank() }
            .orEmpty()
        set(value) = prefs.edit { putString(KEY_CHECKS_PROBLEMS, value.joinToString(LIST_SEPARATOR)) }

    /** v0.60 : dernier jour où Vera a rappelé que la sauvegarde Drive ne part plus. */
    var driveReminded: LocalDate?
        get() = prefs.getLong(KEY_DRIVE_REMINDED, NEVER).takeIf { it != NEVER }?.let(LocalDate::ofEpochDay)
        set(value) = prefs.edit { putLong(KEY_DRIVE_REMINDED, value?.toEpochDay() ?: NEVER) }

    var lastGreeting: Instant?
        get() = prefs.getLong(KEY_LAST_GREETING, NEVER).takeIf { it != NEVER }?.let(Instant::ofEpochMilli)
        set(value) = prefs.edit { putLong(KEY_LAST_GREETING, value?.toEpochMilli() ?: NEVER) }

    /** Taille du texte des écrans de Vera (v0.21). */
    var textSize: TextSize
        get() = TextSize.of(prefs.getString(KEY_TEXT_SIZE, null))
        set(value) = prefs.edit { putString(KEY_TEXT_SIZE, value.name) }

    /** Fond d'écran de l'accueil et du lanceur (v0.31). */
    var wallpaper: WallpaperMode
        get() = WallpaperMode.entries.firstOrNull { it.name == prefs.getString(KEY_WALLPAPER, null) }
            ?: WallpaperMode.THEME
        set(value) = prefs.edit { putString(KEY_WALLPAPER, value.name) }

    /** Tri du carnet de trajets (v0.29). */
    var tripSort: TripSort
        get() = TripSort.entries.firstOrNull { it.name == prefs.getString(KEY_TRIP_SORT, null) } ?: TripSort.RECENT
        set(value) = prefs.edit { putString(KEY_TRIP_SORT, value.name) }

    /** Carnet : trajets séparés par un arrêt court regroupés (v0.29). */
    var tripMerge: Boolean
        get() = prefs.getBoolean(KEY_TRIP_MERGE, false)
        set(value) = prefs.edit { putBoolean(KEY_TRIP_MERGE, value) }

    /** Appels entrants annoncés à voix haute (v0.39), actif par défaut. */
    var announceCalls: Boolean
        get() = prefs.getBoolean(KEY_ANNOUNCE_CALLS, true)
        set(value) = prefs.edit { putBoolean(KEY_ANNOUNCE_CALLS, value) }

    /** Changements de la clim annoncés à voix haute (v0.54), désactivé par défaut. */
    var announceAir: Boolean
        get() = prefs.getBoolean(KEY_ANNOUNCE_AIR, false)
        set(value) = prefs.edit { putBoolean(KEY_ANNOUNCE_AIR, value) }

    /** v0.55 : bilan du trajet ouvert tout seul à l'arrivée, actif par défaut. */
    var tripReportAuto: Boolean
        get() = prefs.getBoolean(KEY_TRIP_REPORT_AUTO, true)
        set(value) = prefs.edit { putBoolean(KEY_TRIP_REPORT_AUTO, value) }

    /** v0.58 : rappel des contrôles avant départ chaque semaine, actif par défaut. */
    var checksReminder: Boolean
        get() = prefs.getBoolean(KEY_CHECKS_REMINDER, true)
        set(value) = prefs.edit { putBoolean(KEY_CHECKS_REMINDER, value) }

    /** v0.58 : pause proposée après 2 h de route (1 h 30 la nuit), active par défaut. */
    var breakReminder: Boolean
        get() = prefs.getBoolean(KEY_BREAK_REMINDER, true)
        set(value) = prefs.edit { putBoolean(KEY_BREAK_REMINDER, value) }

    /** v1.1.0 : rappel de la ceinture après la salutation du démarrage, actif par défaut. */
    var seatbeltReminder: Boolean
        get() = prefs.getBoolean(KEY_SEATBELT_REMINDER, true)
        set(value) = prefs.edit { putBoolean(KEY_SEATBELT_REMINDER, value) }

    /** v0.79 : Vera parle 5 crans au-dessus du volume de lecture en cours, actif par défaut. */
    var voiceBoost: Boolean
        get() = prefs.getBoolean(KEY_VOICE_BOOST, true)
        set(value) = prefs.edit { putBoolean(KEY_VOICE_BOOST, value) }

    /** v0.73 : rappel quand un téléphone est associé mais le Bluetooth coupé, actif par défaut. */
    var bluetoothReminder: Boolean
        get() = prefs.getBoolean(KEY_BLUETOOTH_REMINDER, true)
        set(value) = prefs.edit { putBoolean(KEY_BLUETOOTH_REMINDER, value) }

    /** v0.73 : dernier jour où Vera a rappelé d'allumer le Bluetooth, une fois par jour au plus. */
    var bluetoothReminded: LocalDate?
        get() = prefs.getLong(KEY_BLUETOOTH_REMINDED, NEVER).takeIf { it != NEVER }?.let(LocalDate::ofEpochDay)
        set(value) = prefs.edit { putLong(KEY_BLUETOOTH_REMINDED, value?.toEpochDay() ?: NEVER) }

    /**
     * v0.70 : positions des trajets copiées sur les téléphones associés (Vera Mobile), si le téléphone
     * les accepte aussi ; désactivé par défaut.
     */
    var phonePlaces: Boolean
        get() = prefs.getBoolean(KEY_PHONE_PLACES, false)
        set(value) = prefs.edit { putBoolean(KEY_PHONE_PLACES, value) }

    /** v0.57 : disposition de l'accueil libre (thème Synapse), voir FreeLayout. */
    var freeLayout: String?
        get() = prefs.getString(KEY_FREE_LAYOUT, null)
        set(value) = prefs.edit { putString(KEY_FREE_LAYOUT, value) }

    /** Interrompre Vera à la voix (« stop ») pendant qu'elle parle (v0.42, essai), désactivé par défaut. */
    var voiceInterrupt: Boolean
        get() = prefs.getBoolean(KEY_VOICE_INTERRUPT, false)
        set(value) = prefs.edit { putBoolean(KEY_VOICE_INTERRUPT, value) }

    /** Sons de Vera, vitesse de parole, douceur de nuit et voix choisie (v0.16). */
    var voiceTuning: VoiceTuning
        get() = VoiceTuning(
            sounds = SoundMode.entries.firstOrNull { it.name == prefs.getString(KEY_SOUNDS, null) } ?: SoundMode.ON,
            rate = VoiceTuning.rateOf(prefs.getFloat(KEY_SPEECH_RATE, VoiceTuning.DEFAULT_RATE)),
            nightSoft = prefs.getBoolean(KEY_NIGHT_SOFT, true),
            voiceName = prefs.getString(KEY_VOICE_NAME, null),
        )
        set(value) = prefs.edit {
            putString(KEY_SOUNDS, value.sounds.name)
            putFloat(KEY_SPEECH_RATE, value.rate)
            putBoolean(KEY_NIGHT_SOFT, value.nightSoft)
            putString(KEY_VOICE_NAME, value.voiceName)
        }

    companion object {
        const val TRANSPORT_BLUETOOTH = "BLUETOOTH"
        const val TRANSPORT_WIFI = "WIFI"
        private const val FILE = "vera"
        private const val KEY_FIRST_NAME = "first_name"
        private const val KEY_LAST_GREETING = "last_greeting"
        private const val KEY_WAKE_WORD = "wake_word"
        private const val KEY_AUDIO_CHANNEL = "audio_channel"
        private const val KEY_WAKE_SENSITIVITY = "wake_sensitivity"
        private const val KEY_OBD_ENABLED = "obd_enabled"
        private const val KEY_OBD_ADDRESS = "obd_address"
        private const val KEY_OBD_NAME = "obd_name"
        private const val KEY_OBD_TRANSPORT = "obd_transport"
        private const val KEY_OBD_HOST = "obd_host"
        private const val KEY_OBD_PORT = "obd_port"
        private const val KEY_THEME = "theme"
        private const val KEY_DRIVING_MODE = "driving_mode"
        private const val KEY_DAY_NIGHT = "day_night"
        private const val KEY_COMPATIBILITY = "compatibility_done"
        private const val KEY_WELCOME = "welcome_done"
        private const val KEY_INTERNET = "internet_allowed"
        private const val KEY_CHANNEL = "update_channel"
        private const val KEY_UPDATE_CHECK = "update_checked_at"
        private const val KEY_AVAILABLE = "update_available"
        private const val KEY_SEEN_VERSION = "seen_version"
        private const val KEY_HEALTH_DAY = "health_day"
        private const val KEY_SCREEN_SAVER = "screen_saver"
        private const val KEY_ANNOUNCE_CALLS = "announce_calls"
        private const val KEY_ANNOUNCE_AIR = "announce_air"
        private const val KEY_TRIP_REPORT_AUTO = "trip_report_auto"
        private const val KEY_CHECKS_DONE = "checks_done"
        private const val KEY_FREE_LAYOUT = "free_layout"
        private const val KEY_PHONE_PLACES = "phone_places"
        private const val KEY_BLUETOOTH_REMINDER = "bluetooth_rappel"
        private const val KEY_VOICE_BOOST = "voix_plus_forte"
        private const val KEY_BLUETOOTH_REMINDED = "bluetooth_rappele"
        private const val KEY_CHECKS_REMINDER = "checks_reminder"
        private const val KEY_BREAK_REMINDER = "break_reminder"
        private const val KEY_SEATBELT_REMINDER = "seatbelt_reminder"
        private const val KEY_CHECKS_REMINDED = "checks_reminded"
        private const val KEY_CHECKS_PROBLEMS = "checks_problems"
        private const val KEY_TRIP_PLACES = "trip_places"
        private const val KEY_DRIVE_REMINDED = "drive_reminded"
        private const val LIST_SEPARATOR = "\n"
        private const val KEY_VOICE_INTERRUPT = "voice_interrupt"
        private const val KEY_ENGINE_SENSORS = "engine_sensors"
        private const val KEY_TEXT_SIZE = "text_size"
        private const val KEY_WALLPAPER = "wallpaper"
        private const val KEY_TRIP_SORT = "trip_sort"
        private const val KEY_TRIP_MERGE = "trip_merge"
        private const val KEY_SOUNDS = "sounds"
        private const val KEY_SPEECH_RATE = "speech_rate"
        private const val KEY_NIGHT_SOFT = "night_soft"
        private const val KEY_VOICE_NAME = "voice_name"
        private const val NEVER = -1L
    }
}
