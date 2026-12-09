package com.fasosoft.vera.data

import android.content.Context
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings

/** Enregistre les réglages de l'alerte de vitesse sur l'appareil. */
class SpeedSettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(phrases: SpeedPhrases): SpeedSettings =
        SpeedSettings.fromJsonOrNull(prefs.getString(KEY, null)) ?: SpeedSettings.defaults(phrases)

    fun save(settings: SpeedSettings) {
        prefs.edit().putString(KEY, settings.toJson()).apply()
    }

    private companion object {
        const val FILE = "vera_speed"
        const val KEY = "settings"
    }
}
