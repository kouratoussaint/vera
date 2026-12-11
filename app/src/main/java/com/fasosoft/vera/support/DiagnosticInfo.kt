package com.fasosoft.vera.support

import android.content.Context
import android.os.Build
import com.fasosoft.vera.BuildConfig
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.launcher.InstalledApps
import com.fasosoft.vera.launcher.LauncherMode
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.vehicle.Garages
import java.time.Instant

/** État de l'appareil et des réglages de Vera, en tête du rapport de diagnostic. */
object DiagnosticInfo {
    fun collect(context: Context): List<Pair<String, String>> {
        val preferences = VeraPreferences(context)
        val wake = if (preferences.wakeWordEnabled) "activé (${preferences.wakeSensitivity})" else "désactivé"
        return listOf(
            "Version de Vera" to "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            "Stabilité" to StabilityRecord.current(context).summary(Instant.now()),
            // v0.42 : compteurs seulement, jamais le texte des phrases
            "Compréhension" to UnderstandingRecord.current(context).summary(),
            "Appareil" to "${Build.MANUFACTURER} ${Build.MODEL}",
            "Écran" to context.resources.displayMetrics.let {
                "${it.widthPixels} × ${it.heightPixels}, ${it.densityDpi} dpi"
            },
            "Android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), build ${Build.DISPLAY}",
            "Moteur vocal" to (VeraState.voiceEngine.value ?: "inconnu"),
            "Voix" to VeraState.voice.value.name,
            "Canal audio" to VeraState.audioChannel.value.name,
            "Mot de réveil" to wake,
            "Thème" to preferences.theme.name,
            "GPS" to VeraState.speed.value.gps.name,
            "OBD" to VeraState.obd.value.status.name,
            "Lanceur" to launcher(context),
            "Applis installées" to apps(context),
        )
    }

    private fun launcher(context: Context): String = when {
        !LauncherMode.enabled(context) -> "désactivé"
        LauncherMode.isDefault(context) -> "écran d'accueil"
        else -> "activé, pas encore choisi comme écran d'accueil"
    }

    /**
     * Nom et paquet des applis qu'on peut ouvrir, pour régler les raccourcis du lanceur selon
     * l'autoradio. Aucune donnée de ces applis n'est lue.
     */
    private fun apps(context: Context): String = InstalledApps(context).load()
        .sortedBy { it.label.lowercase() }
        .joinToString("\n  ", prefix = "\n  ") { "${it.label} (${it.packageName})" }

    /** Ce qui ne doit pas quitter l'appareil en clair : prénoms, véhicules, VIN et nom du boîtier OBD. */
    fun secrets(context: Context): List<String> = Garages.names() + listOfNotNull(VeraPreferences(context).obdName)
}
