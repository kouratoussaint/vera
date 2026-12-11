package com.fasosoft.vera

import android.content.Intent
import android.os.Bundle
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.launcher.LauncherActivity
import com.fasosoft.vera.ui.CompatibilityActivity
import com.fasosoft.vera.ui.VeraActivity

/**
 * Entrée de l'appli (icône, notification). v0.43 : un seul accueil, le lanceur
 * ([LauncherActivity]) ; cette entrée l'ouvre et se referme aussitôt. Au premier lancement,
 * l'assistant de compatibilité (F34) s'ouvre par-dessus.
 */
class MainActivity : VeraActivity() {
    override val showsDriving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Intent(this, LauncherActivity::class.java))
        if (!VeraPreferences(this).compatibilityDone && savedInstanceState == null) {
            startActivity(Intent(this, CompatibilityActivity::class.java))
        }
        finish()
    }
}
