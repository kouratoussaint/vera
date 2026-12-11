package com.fasosoft.vera.support

import android.content.Context
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.ui.VeraTheme
import java.time.Duration
import java.time.Instant

/**
 * v0.51.1 : si Vera a planté deux fois en quelques minutes, le thème choisi est remis à Aurore
 * avant d'ouvrir le moindre écran. Un thème qui ne s'ouvre pas sur un autoradio (comme Lagon,
 * Cadran et Course sous Android 8.1 en v0.50 et v0.51) ne peut plus bloquer Vera : elle repart en Aurore et
 * le dit au journal.
 */
object ThemeRescue {
    private const val WINDOW_MINUTES = 3L
    private const val CRASHES = 2
    private val WINDOW: Duration = Duration.ofMinutes(WINDOW_MINUTES)

    fun applyIfNeeded(context: Context, now: Instant = Instant.now()) {
        val preferences = VeraPreferences(context)
        val theme = preferences.theme
        if (theme == VeraTheme.AURORE || !looping(StabilityRecord.current(context).crashes, now)) return
        preferences.theme = VeraTheme.AURORE
        DiagnosticLog.warn(Area.APP, "Thème ${theme.name.lowercase()} remis à Aurore après $CRASHES plantages de suite")
    }

    /** Vrai si au moins [CRASHES] plantages tombent dans les [WINDOW] dernières minutes. */
    internal fun looping(crashes: List<Instant>, now: Instant): Boolean =
        crashes.count { !it.isBefore(now.minus(WINDOW)) } >= CRASHES
}
