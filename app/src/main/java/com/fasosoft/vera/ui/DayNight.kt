package com.fasosoft.vera.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.feature.greeting.SunTimes
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Choix du conducteur pour la variante de jour des thèmes (F28). */
enum class DayNightMode { AUTO, NIGHT, DAY }

/**
 * Variante de jour ou de nuit du thème (F28). En automatique, le thème clair s'affiche entre le lever
 * et le coucher du soleil, calculés sans internet à partir de la dernière position connue de
 * l'appareil (jamais enregistrée par Vera) ; sans position, Ouagadougou sert de référence.
 */
object DayNight {
    private val day = MutableStateFlow(false)

    val isDay: StateFlow<Boolean> = day.asStateFlow()

    /** Recalcule ; à appeler au démarrage d'un écran et régulièrement par le service. */
    fun refresh(context: Context) {
        day.value = when (VeraPreferences(context).dayNight) {
            DayNightMode.DAY -> true
            DayNightMode.NIGHT -> false
            DayNightMode.AUTO -> {
                val (latitude, longitude) = position(context) ?: OUAGADOUGOU
                SunTimes.isDay(Instant.now(), latitude, longitude)
            }
        }
    }

    // Autorisation vérifiée juste avant
    @SuppressLint("MissingPermission")
    private fun position(context: Context): Pair<Double, Double>? {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val manager = context.getSystemService(LocationManager::class.java)?.takeIf { granted } ?: return null
        val providers =
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        val location = providers.firstNotNullOfOrNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
        return location?.let { it.latitude to it.longitude }
    }

    private const val OUAGA_LATITUDE = 12.37
    private const val OUAGA_LONGITUDE = -1.52
    private val OUAGADOUGOU = OUAGA_LATITUDE to OUAGA_LONGITUDE
}
