package com.fasosoft.vera.support

import android.content.Context
import androidx.core.content.edit
import com.fasosoft.vera.core.support.PasswordReminder

/**
 * v0.45 : date de la dernière vérification (ou du choix) du mot de passe de sauvegarde, pour le
 * rappel tous les 30 jours. Seule la date est gardée, jamais le mot de passe.
 */
object PasswordChecks {
    private const val FILE = "vera_sauvegarde_rappel"
    private const val CHECKED_AT = "checked_at"

    fun mark(context: Context) = prefs(context).edit { putLong(CHECKED_AT, System.currentTimeMillis()) }

    fun lastCheck(context: Context): Long? = prefs(context).getLong(CHECKED_AT, 0L).takeIf { it > 0 }

    /** Vrai s'il est temps de proposer de vérifier le mot de passe. */
    fun due(context: Context): Boolean =
        PasswordReminder.due(BackupKeys.isSet(context), lastCheck(context), System.currentTimeMillis())

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
