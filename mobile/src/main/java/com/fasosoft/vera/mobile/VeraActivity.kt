package com.fasosoft.vera.mobile

import android.content.Context
import androidx.activity.ComponentActivity
import com.fasosoft.vera.mobile.ui.NightMode

/**
 * Base des écrans de Vera Mobile (0.8) : ils suivent le réglage Mode nuit de l'appli
 * (automatique comme le téléphone, toujours nuit ou toujours jour).
 */
abstract class VeraActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        NightMode.override(newBase)?.let(::applyOverrideConfiguration)
    }
}
