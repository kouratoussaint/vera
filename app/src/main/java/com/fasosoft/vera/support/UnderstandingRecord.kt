package com.fasosoft.vera.support

import android.content.Context
import androidx.core.content.edit
import com.fasosoft.vera.core.support.Understanding

/**
 * Compréhension mesurée sur l'autoradio (v0.42), dans des préférences à part : deux compteurs et,
 * seulement si le conducteur l'a demandé, les 20 dernières phrases non comprises. Ces phrases ne
 * vont ni dans le journal, ni dans les rapports, ni dans la sauvegarde.
 */
object UnderstandingRecord {
    /** Fichier de préférences, laissé hors des sauvegardes. */
    const val FILE = "vera_comprehension"
    private const val PREFS = FILE
    private const val KEY_HEARD = "heard"
    private const val KEY_MISSED = "missed"
    private const val KEY_RECENT = "recent"
    private const val KEY_KEEP = "keep"
    private const val SEPARATOR = "\n"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun current(context: Context): Understanding = prefs(context).let { prefs ->
        Understanding(
            heard = prefs.getInt(KEY_HEARD, 0),
            missed = prefs.getInt(KEY_MISSED, 0),
            recent = prefs.getString(KEY_RECENT, null)?.split(SEPARATOR)?.filter { it.isNotBlank() }.orEmpty(),
        )
    }

    /** Une phrase entendue ; son texte n'est gardé que si l'option est active et qu'elle n'est pas comprise. */
    fun record(context: Context, heard: String, understood: Boolean) {
        val next = current(context).record(understood, heard.takeIf { keepMissed(context) })
        prefs(context).edit {
            putInt(KEY_HEARD, next.heard)
            putInt(KEY_MISSED, next.missed)
            putString(KEY_RECENT, next.recent.joinToString(SEPARATOR) { it.replace(SEPARATOR, " ") })
        }
    }

    /** Option « garder les 20 dernières phrases non comprises », désactivée par défaut. */
    fun keepMissed(context: Context): Boolean = prefs(context).getBoolean(KEY_KEEP, false)

    /** Désactiver l'option efface aussitôt les phrases gardées. */
    fun setKeepMissed(context: Context, keep: Boolean) {
        prefs(context).edit {
            putBoolean(KEY_KEEP, keep)
            if (!keep) remove(KEY_RECENT)
        }
    }

    fun reset(context: Context) {
        prefs(context).edit { clear() }
    }
}
