package com.fasosoft.vera.ui

import android.os.SystemClock
import android.view.View
import com.fasosoft.vera.R
import com.fasosoft.vera.databinding.LayoutDrivingBinding
import com.fasosoft.vera.feature.speed.DrivingMode
import com.fasosoft.vera.feature.speed.SpeedSettings
import com.fasosoft.vera.service.LiveSpeed

/**
 * Écran simplifié de l'accueil en roulant (F27) : vitesse, limite, heure et le bouton « Parler à
 * Vera ». L'alerte de vitesse s'affiche par-dessus.
 */
class DrivingScreen(private val binding: LayoutDrivingBinding, onTalk: () -> Unit) {
    private val mode = DrivingMode()

    init {
        binding.drivingTalk.setOnClickListener { onTalk() }
    }

    /** Affiche ou referme l'écran de conduite ; renvoie vrai s'il est affiché. */
    fun render(live: LiveSpeed, settings: SpeedSettings, enabled: Boolean): Boolean {
        val driving = enabled && mode.onSpeed(live.speedKmh, SystemClock.elapsedRealtime())
        binding.root.visibility = if (driving) View.VISIBLE else View.GONE
        if (!driving) return false
        val context = binding.root.context
        val profile = settings.activeProfile
        binding.drivingSpeed.text = live.speedKmh?.toString() ?: context.getString(R.string.speed_no_value)
        binding.drivingLimit.text = context.getString(R.string.speed_profile_chip, profile.name, profile.limitKmh)
        val speed = live.speedKmh ?: 0
        val color = when {
            speed > profile.limitKmh + settings.toleranceKmh -> R.attr.veraDanger
            speed > profile.limitKmh -> R.attr.veraWarning
            else -> R.attr.veraText
        }
        binding.drivingSpeed.setTextColor(context.themeColor(color))
        return true
    }
}
