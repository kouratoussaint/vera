package com.fasosoft.vera

import android.app.Application
import android.os.Build
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.service.VoiceTuningState
import com.fasosoft.vera.support.BackupRestore
import com.fasosoft.vera.support.DiagnosticLog
import com.fasosoft.vera.support.ThemeRescue

class VeraApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // F30 : une sauvegarde restaurée remplace les données avant que quoi que ce soit ne les ouvre
        val restored = BackupRestore.applyPending(this)
        DiagnosticLog.init(this)
        if (restored) DiagnosticLog.info(Area.APP, "Sauvegarde restaurée")
        DiagnosticLog.info(
            Area.APP,
            "Démarrage de Vera ${BuildConfig.VERSION_NAME} sur ${Build.MANUFACTURER} ${Build.MODEL}, " +
                "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        )
        // v0.51.1 : deux plantages de suite → retour au thème Aurore avant d'ouvrir un écran
        ThemeRescue.applyIfNeeded(this)
        VeraState.init(this)
        VoiceTuningState.init(this)
    }
}
