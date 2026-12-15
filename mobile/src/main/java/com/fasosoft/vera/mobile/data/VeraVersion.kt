package com.fasosoft.vera.mobile.data

import android.content.Context
import androidx.core.content.edit

/**
 * Dev Vera Mobile, Vera Mobile 0.16 : version de Vera donnée à chaque liaison (« welcome »), gardée
 * pour savoir ce qu'elle accepte. Vera 0.78 et plus garde le modèle de la voiture ; version encore
 * inconnue (pas de liaison depuis la mise à jour) : on suppose que oui, un refus le dira.
 */
internal object VeraVersion {
    private const val FILE = "vera_mobile_vera"
    private const val KEY = "version"
    private const val KEEPS_CAR = "0.78"

    fun keep(context: Context, version: String) = prefs(context).edit { putString(KEY, version) }

    fun of(context: Context): String? = prefs(context).getString(KEY, null)

    /** Vera garde la marque, le modèle, l'année, la carrosserie et la couleur (demande 2, Vera 0.78). */
    fun keepsCar(context: Context): Boolean = of(context)?.let { atLeast(it, KEEPS_CAR) } ?: true

    fun clear(context: Context) = prefs(context).edit { clear() }

    /** « 0.79.0 » ≥ « 0.78 » ; un texte illisible compte pour une ancienne version. */
    fun atLeast(version: String, minimum: String): Boolean {
        val have = parts(version)
        val need = parts(minimum)
        val first = have.zip(need).firstOrNull { (a, b) -> a != b }
        return if (first != null) first.first > first.second else have.size >= need.size
    }

    private fun parts(version: String): List<Int> =
        version.trim().removePrefix("v").split('.').map { part -> part.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
