package com.fasosoft.vera.data

import android.content.Context
import androidx.core.content.edit
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings

/** Enregistre les réglages de l'alerte de vitesse d'un conducteur (F19) sur l'appareil. */
class SpeedSettingsStore(context: Context, driverId: Int) {
    private val prefs = context.applicationContext.getSharedPreferences(
        GarageFiles.speed(driverId),
        Context.MODE_PRIVATE,
    )

    fun load(phrases: SpeedPhrases): SpeedSettings =
        SpeedSettings.fromJsonOrNull(prefs.getString(KEY, null)) ?: SpeedSettings.defaults(phrases)

    fun save(settings: SpeedSettings) {
        prefs.edit { putString(KEY, settings.toJson()) }
    }

    private companion object {
        const val KEY = "settings"
    }
}
