package com.fasosoft.vera.support

import android.annotation.SuppressLint
import android.content.Context
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.Stability
import com.fasosoft.vera.core.support.TrialResult
import com.fasosoft.vera.core.support.Trials
import java.time.Instant

/**
 * Plantages et démarrages de Vera (v0.40), gardés sur l'appareil pour mesurer la stabilité :
 * le critère de la v1.0 est 14 jours sans plantage. Seuls des instants sont gardés.
 */
object StabilityRecord {
    private const val FILE = "vera_stabilite"
    private const val KEY_CRASHES = "crashes"
    private const val KEY_STARTS = "starts"
    private const val KEY_SINCE = "since"

    /** Un démarrage du processus de Vera (allumage, reprise après un plantage ou un arrêt par Android). */
    fun processStarted(context: Context) {
        add(context, KEY_STARTS, sync = false)
        DiagnosticLog.info(Area.APP, "Stabilité : ${current(context).summary(Instant.now())}")
    }

    /** Appelé par le gestionnaire de plantage : écrit tout de suite, l'appli va s'arrêter. */
    fun crash(context: Context) = add(context, KEY_CRASHES, sync = true)

    fun current(context: Context): Stability {
        val prefs = prefs(context)
        val since = prefs.getLong(KEY_SINCE, 0L).takeIf { it > 0 }
            ?: System.currentTimeMillis().also { prefs.edit().putLong(KEY_SINCE, it).apply() }
        return Stability(instants(context, KEY_CRASHES), instants(context, KEY_STARTS), Instant.ofEpochMilli(since))
    }

    /** Nouvelle période de mesure (par exemple après une nouvelle version). */
    fun reset(context: Context) {
        prefs(context).edit().clear().putLong(KEY_SINCE, System.currentTimeMillis()).apply()
    }

    private fun instants(context: Context, key: String): List<Instant> =
        prefs(context).getString(key, null).orEmpty().split(',').mapNotNull { it.toLongOrNull() }
            .map(Instant::ofEpochMilli)

    @SuppressLint("ApplySharedPref") // un plantage doit être écrit avant que le processus s'arrête
    private fun add(context: Context, key: String, sync: Boolean) {
        val kept = (instants(context, key).map { it.toEpochMilli() } + System.currentTimeMillis())
            .takeLast(Stability.KEPT)
        val edit = prefs(context).edit().putString(key, kept.joinToString(","))
        if (sync) edit.commit() else edit.apply()
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}

/** Résultats des 30 essais sur l'autoradio (v0.40), cochés dans l'écran Essais. */
object TrialStore {
    private const val FILE = "vera_essais"
    private const val KEY = "results"

    fun results(context: Context) = Trials.decode(prefs(context).getString(KEY, null))

    fun set(context: Context, id: String, result: TrialResult) {
        val next = results(context) + (id to result)
        prefs(context).edit().putString(KEY, Trials.encode(next)).apply()
    }

    fun clear(context: Context) = prefs(context).edit().remove(KEY).apply()

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
