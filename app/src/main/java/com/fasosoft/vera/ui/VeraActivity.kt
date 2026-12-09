package com.fasosoft.vera.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.service.VeraState
import kotlinx.coroutines.launch

/**
 * Base des écrans de Vera : applique le thème choisi avant de dessiner l'écran, et redessine
 * l'écran quand le thème change, que ce soit depuis « Apparence », à la voix, ou pendant qu'il
 * était en arrière-plan.
 */
abstract class VeraActivity : ComponentActivity() {
    private var appliedTheme: VeraTheme = VeraTheme.DEFAULT

    override fun onCreate(savedInstanceState: Bundle?) {
        appliedTheme = VeraPreferences(this).theme
        setTheme(appliedTheme.style)
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                VeraState.theme.collect { if (it != appliedTheme) recreate() }
            }
        }
    }
}
