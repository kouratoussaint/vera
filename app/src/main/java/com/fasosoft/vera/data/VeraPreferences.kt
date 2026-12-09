package com.fasosoft.vera.data

import android.content.Context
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

    var lastGreeting: Instant?
        get() = prefs.getLong(KEY_LAST_GREETING, NEVER).takeIf { it != NEVER }?.let(Instant::ofEpochMilli)
        set(value) = prefs.edit().putLong(KEY_LAST_GREETING, value?.toEpochMilli() ?: NEVER).apply()

    private companion object {
        const val FILE = "vera"
        const val KEY_FIRST_NAME = "first_name"
        const val KEY_LAST_GREETING = "last_greeting"
        const val KEY_WAKE_WORD = "wake_word"
        const val NEVER = -1L
    }
}
