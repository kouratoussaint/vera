package com.fasosoft.vera.mobile.ui

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import com.fasosoft.vera.mobile.AppPrefs
import com.fasosoft.vera.mobile.R

/**
 * Mode nuit de Vera Mobile (Réglages › Cette appli › Mode nuit, 0.8) : automatique (comme le
 * téléphone, par défaut), toujours nuit ou toujours jour. Appliqué à chaque écran
 * ([com.fasosoft.vera.mobile.VeraActivity]).
 */
internal object NightMode {
    const val AUTO = "auto"
    const val NIGHT = "nuit"
    const val DAY = "jour"
    val CHOICES = listOf(AUTO, NIGHT, DAY)

    /** La configuration à imposer à un écran, ou null pour suivre le téléphone. */
    fun override(base: Context): Configuration? {
        val bits = when (AppPrefs(base).night) {
            NIGHT -> Configuration.UI_MODE_NIGHT_YES
            DAY -> Configuration.UI_MODE_NIGHT_NO
            else -> null
        } ?: return null
        return Configuration(base.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or bits
        }
    }

    @StringRes
    fun label(choice: String) = when (choice) {
        NIGHT -> R.string.night_always
        DAY -> R.string.day_always
        else -> R.string.night_auto
    }

    @StringRes
    fun short(choice: String) = when (choice) {
        NIGHT -> R.string.night_short_night
        DAY -> R.string.night_short_day
        else -> R.string.night_short_auto
    }
}
