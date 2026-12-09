package com.fasosoft.vera.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import com.fasosoft.vera.data.VeraPreferences

/**
 * Base des écrans de Vera : applique le thème choisi avant de dessiner l'écran,
 * et redessine l'écran au retour si le thème a changé entre-temps (écrans restés en mémoire).
 */
abstract class VeraActivity : ComponentActivity() {
    private var appliedTheme: VeraTheme = VeraTheme.DEFAULT

    override fun onCreate(savedInstanceState: Bundle?) {
        appliedTheme = VeraPreferences(this).theme
        setTheme(appliedTheme.style)
        super.onCreate(savedInstanceState)
    }

    override fun onResume() {
        super.onResume()
        if (VeraPreferences(this).theme != appliedTheme) recreate()
    }
}
