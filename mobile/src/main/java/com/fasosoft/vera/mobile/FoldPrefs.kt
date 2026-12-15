package com.fasosoft.vera.mobile

import android.content.Context
import androidx.core.content.edit
import com.fasosoft.vera.mobile.data.Level

/**
 * Dev Vera Mobile, Vera Mobile 0.14 : ce qui est ouvert dans les listes repliables (carnet de
 * trajets, pleins par mois) et le niveau de départ du carnet, gardés d'une ouverture à l'autre.
 * Un ensemble jamais enregistré vaut null : l'écran ouvre alors la partie en cours.
 */
internal class FoldPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var level: Level
        get() = Level.entries.firstOrNull { it.name == prefs.getString(LEVEL, null) } ?: Level.MONTH
        set(value) = prefs.edit { putString(LEVEL, value.name) }

    fun opened(list: String): Set<String>? = prefs.getStringSet(list, null)?.toSet()

    fun open(list: String, keys: Set<String>) = prefs.edit { putStringSet(list, keys.toSet()) }

    companion object {
        const val TRIPS = "trajets_ouverts"
        const val FILLS = "pleins_ouverts"
        private const val FILE = "vera_mobile_replis"
        private const val LEVEL = "niveau_trajets"
    }
}
