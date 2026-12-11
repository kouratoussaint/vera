package com.fasosoft.vera.ui

import android.widget.FrameLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.LayoutDrivingBinding
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.service.VeraState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Mode conduite sur tous les écrans (v0.43) : au-dessus de 10 km/h, si le mode conduite est
 * activé, l'écran simplifié ([DrivingScreen] : vitesse, limite, « Parler à Vera ») couvre l'écran
 * ouvert, comme sur l'accueil ; il se retire à l'arrêt. Le bouton « Arrête de parler » reste
 * au-dessus.
 */
internal object DrivingOverlay {
    private const val TICK_MS = 2_000L

    fun attach(activity: VeraActivity) {
        val binding = LayoutDrivingBinding.inflate(activity.layoutInflater)
        activity.addContentView(
            binding.root,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
        )
        val screen = DrivingScreen(binding) { ListeningActivity.open(activity) }
        val preferences = VeraPreferences(activity)
        val render = { screen.render(VeraState.speed.value, VeraState.speedSettings.value, preferences.drivingMode) }
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { combine(VeraState.speed, VeraState.speedSettings) { _, _ -> }.collect { render() } }
                // Le mode conduite attend quelques secondes à l'arrêt avant de se retirer
                launch {
                    while (true) {
                        delay(TICK_MS)
                        render()
                    }
                }
            }
        }
    }
}
