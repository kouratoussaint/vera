package com.fasosoft.vera.mobile

import android.content.Context
import androidx.core.content.edit

/** Réglages propres au téléphone (Réglages › Sons de l'appli, Animations). */
internal class AppPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var sound: Boolean
        get() = prefs.getBoolean(SOUND, true)
        set(value) = prefs.edit { putBoolean(SOUND, value) }

    var motion: Boolean
        get() = prefs.getBoolean(MOTION, true)
        set(value) = prefs.edit { putBoolean(MOTION, value) }

    private companion object {
        const val FILE = "vera_mobile_reglages"
        const val SOUND = "sons"
        const val MOTION = "animations"
    }
}
