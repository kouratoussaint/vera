package com.fasosoft.vera.support

import android.content.Context
import android.os.Build
import com.fasosoft.vera.BuildConfig
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.vehicle.Garages

/** État de l'appareil et des réglages de Vera, en tête du rapport de diagnostic. */
object DiagnosticInfo {
    fun collect(context: Context): List<Pair<String, String>> {
        val preferences = VeraPreferences(context)
        val wake = if (preferences.wakeWordEnabled) "activé (${preferences.wakeSensitivity})" else "désactivé"
        return listOf(
            "Version de Vera" to "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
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
        )
    }

    /** Ce qui ne doit pas quitter l'appareil en clair : prénoms, véhicules, VIN et nom du boîtier OBD. */
    fun secrets(context: Context): List<String> = Garages.names() + listOfNotNull(VeraPreferences(context).obdName)
}
