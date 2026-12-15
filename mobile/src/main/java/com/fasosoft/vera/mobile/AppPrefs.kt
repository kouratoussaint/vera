package com.fasosoft.vera.mobile

import android.content.Context
import androidx.core.content.edit

/** Réglages propres au téléphone (Réglages › Mode nuit, Sons de l'appli, Animations, Lieux des trajets). */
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

    /** Copie de la sauvegarde de Vera sur le téléphone (maquette MobileReglages : activée). */
    var backup: Boolean
        get() = prefs.getBoolean(BACKUP, true)
        set(value) = prefs.edit { putBoolean(BACKUP, value) }

    /** Rappels en notification sur ce téléphone (échéances, entretiens, contrôles). */
    var reminders: Boolean
        get() = prefs.getBoolean(REMINDERS, true)
        set(value) = prefs.edit { putBoolean(REMINDERS, value) }

    /** Alerte de consommation (0.19) : carte dans Carburant et notification, une fois par mois. */
    var fuelAlert: Boolean
        get() = prefs.getBoolean(FUEL_ALERT, true)
        set(value) = prefs.edit { putBoolean(FUEL_ALERT, value) }

    /** Rappels déjà envoyés (clé de chaque rappel), pour ne jamais les répéter. */
    var reminded: Set<String>
        get() = prefs.getStringSet(REMINDED, emptySet()).orEmpty().toSet()
        set(value) = prefs.edit { putStringSet(REMINDED, value) }

    /** Mode nuit de l'appli : `auto` (comme le téléphone), `nuit` ou `jour` (voir NightMode). */
    var night: String
        get() = prefs.getString(NIGHT, null) ?: "auto"
        set(value) = prefs.edit { putString(NIGHT, value) }

    private companion object {
        const val FILE = "vera_mobile_reglages"
        const val SOUND = "sons"
        const val MOTION = "animations"
        const val PLACES = "lieux_trajets"
        const val CHECKS_WEEK = "controles_semaine"
        const val CHECKS_DONE = "controles_faits"
        const val BACKUP = "copie_sauvegarde"
        const val REMINDERS = "rappels"
        const val REMINDED = "rappels_envoyes"
        const val FUEL_ALERT = "alerte_conso"
        const val NIGHT = "mode_nuit"
    }
}
