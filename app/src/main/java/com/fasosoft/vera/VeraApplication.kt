package com.fasosoft.vera

import android.app.Application
import android.os.Build
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.support.DiagnosticLog
import com.fasosoft.vera.vehicle.VehicleState

class VeraApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        DiagnosticLog.init(this)
        DiagnosticLog.info(
            Area.APP,
            "Démarrage de Vera ${BuildConfig.VERSION_NAME} sur ${Build.MANUFACTURER} ${Build.MODEL}, " +
                "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        )
        VeraState.init(this)
        VehicleState.init(this)
    }
}
