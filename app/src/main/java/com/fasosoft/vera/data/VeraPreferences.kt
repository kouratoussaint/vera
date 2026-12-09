package com.fasosoft.vera.data

import android.content.Context
import com.fasosoft.vera.core.voice.AudioChannel
import com.fasosoft.vera.feature.assistant.wake.WakeSensitivity
import com.fasosoft.vera.ui.VeraTheme
import java.time.Instant

/** Réglages simples de Vera, conservés sur l'appareil. */
class VeraPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var firstName: String
        get() = prefs.getString(KEY_FIRST_NAME, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_FIRST_NAME, value.trim()).apply()

    /** Mot de réveil « Vera » : désactivé par défaut, le micro n'écoute qu'après accord du conducteur. */
    var wakeWordEnabled: Boolean
        get() = prefs.getBoolean(KEY_WAKE_WORD, false)
        set(value) = prefs.edit().putBoolean(KEY_WAKE_WORD, value).apply()

    /** Sensibilité du mot de réveil, réglée depuis l'écran « Son de Vera ». */
    var wakeSensitivity: WakeSensitivity
        get() = WakeSensitivity.fromName(prefs.getString(KEY_WAKE_SENSITIVITY, null))
        set(value) = prefs.edit().putString(KEY_WAKE_SENSITIVITY, value.name).apply()

    /** Canal audio choisi par le conducteur depuis l'écran « Son de Vera ». */
    var audioChannel: AudioChannel
        get() = AudioChannel.fromName(prefs.getString(KEY_AUDIO_CHANNEL, null))
        set(value) = prefs.edit().putString(KEY_AUDIO_CHANNEL, value.name).apply()

    /** Apparence choisie depuis l'écran « Apparence » ; Aurore par défaut. */
    var theme: VeraTheme
        get() = VeraTheme.fromName(prefs.getString(KEY_THEME, null))
        set(value) = prefs.edit().putString(KEY_THEME, value.name).apply()

    /** Lecture OBD-II activée, et boîtier ELM327 choisi (adresse et nom Bluetooth). */
    var obdEnabled: Boolean
        get() = prefs.getBoolean(KEY_OBD_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_OBD_ENABLED, value).apply()

    var obdAddress: String?
        get() = prefs.getString(KEY_OBD_ADDRESS, null)
        set(value) = prefs.edit().putString(KEY_OBD_ADDRESS, value).apply()

    var obdName: String?
        get() = prefs.getString(KEY_OBD_NAME, null)
        set(value) = prefs.edit().putString(KEY_OBD_NAME, value).apply()

    var lastGreeting: Instant?
        get() = prefs.getLong(KEY_LAST_GREETING, NEVER).takeIf { it != NEVER }?.let(Instant::ofEpochMilli)
        set(value) = prefs.edit().putLong(KEY_LAST_GREETING, value?.toEpochMilli() ?: NEVER).apply()

    private companion object {
        const val FILE = "vera"
        const val KEY_FIRST_NAME = "first_name"
        const val KEY_LAST_GREETING = "last_greeting"
        const val KEY_WAKE_WORD = "wake_word"
        const val KEY_AUDIO_CHANNEL = "audio_channel"
        const val KEY_WAKE_SENSITIVITY = "wake_sensitivity"
        const val KEY_OBD_ENABLED = "obd_enabled"
        const val KEY_OBD_ADDRESS = "obd_address"
        const val KEY_OBD_NAME = "obd_name"
        const val KEY_THEME = "theme"
        const val NEVER = -1L
    }
}
