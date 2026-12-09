package com.fasosoft.vera.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.service.VeraState
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Base des écrans de Vera : met l'écran à l'échelle des maquettes ([MockupScale]), applique le
 * thème choisi, dans sa variante de jour ou de nuit (F28),
 * avant de dessiner l'écran, et redessine l'écran dès que l'un ou l'autre change, y compris
 * pendant qu'il était en arrière-plan.
 */
abstract class VeraActivity : ComponentActivity() {
    private var appliedTheme: VeraTheme = VeraTheme.DEFAULT
    private var appliedDay = false

    /** Maquettes à l'échelle de l'écran (1 px = 1 dp sur 1280 × 800), fenêtres de saisie comprises. */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        MockupScale.override(newBase)?.let(::applyOverrideConfiguration)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        DayNight.refresh(this)
        appliedTheme = VeraPreferences(this).theme
        appliedDay = DayNight.isDay.value
        setTheme(if (appliedDay) appliedTheme.dayStyle else appliedTheme.style)
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) = AppForeground.onStart()

                override fun onStop(owner: LifecycleOwner) = AppForeground.onStop()
            },
        )
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                DayNight.refresh(this@VeraActivity)
                combine(VeraState.theme, DayNight.isDay, ::Pair).collect { (theme, day) ->
                    if (theme != appliedTheme || day != appliedDay) recreate()
                }
            }
        }
    }
}
