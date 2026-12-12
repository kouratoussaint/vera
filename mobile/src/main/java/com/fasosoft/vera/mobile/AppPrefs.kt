package com.fasosoft.vera.mobile

import android.content.Context
import androidx.core.content.edit

/** Réglages propres au téléphone (Réglages › Sons de l'appli, Animations, Lieux des trajets). */
internal class AppPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var sound: Boolean
        get() = prefs.getBoolean(SOUND, true)
        set(value) = prefs.edit { putBoolean(SOUND, value) }

    var motion: Boolean
        get() = prefs.getBoolean(MOTION, true)
        set(value) = prefs.edit { putBoolean(MOTION, value) }

    /** Le téléphone accepte les positions des trajets (il faut aussi l'accord de Vera). Non par défaut. */
    var places: Boolean
        get() = prefs.getBoolean(PLACES, false)
        set(value) = prefs.edit { putBoolean(PLACES, value) }

    /** Contrôles de la semaine cochés ([checksWeek] : semaine où ils l'ont été, « 2026-W50 »). */
    var checksWeek: String?
        get() = prefs.getString(CHECKS_WEEK, null)
        set(value) = prefs.edit { putString(CHECKS_WEEK, value) }

    var checksDone: Set<String>
        get() = prefs.getStringSet(CHECKS_DONE, emptySet()).orEmpty().toSet()
        set(value) = prefs.edit { putStringSet(CHECKS_DONE, value) }

    private companion object {
        const val FILE = "vera_mobile_reglages"
        const val SOUND = "sons"
        const val MOTION = "animations"
        const val PLACES = "lieux_trajets"
        const val CHECKS_WEEK = "controles_semaine"
        const val CHECKS_DONE = "controles_faits"
    }
}
