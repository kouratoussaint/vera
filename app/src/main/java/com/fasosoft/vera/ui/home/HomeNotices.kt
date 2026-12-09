package com.fasosoft.vera.ui.home

import android.Manifest
import android.content.Intent
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.fasosoft.vera.service.LocationPermissions
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.ui.SystemScreens

/**
 * Autorisations et réglages demandés depuis l'accueil (appli ou lanceur) : notifications,
 * position, voix française. À créer avec l'activité, avant son démarrage.
 */
class HomeNotices(private val activity: ComponentActivity) {
    private val notifications =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
    private val location =
        activity.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            VeraService.start(activity)
        }
    private val background =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { VeraService.start(activity) }

    /** Au lancement : notifications, position, puis le service de Vera. */
    fun start() {
        SystemScreens.askNotifications(activity, notifications)
        if (!LocationPermissions.hasPrecise(activity)) location.launch(LocationPermissions.FOREGROUND)
        VeraService.start(activity)
    }

    fun handle(notice: HomeNotice) = when (notice) {
        HomeNotice.LOCATION_PERMISSION -> location.launch(LocationPermissions.FOREGROUND)
        HomeNotice.GPS_OFF -> SystemScreens.open(activity, Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        HomeNotice.FRENCH_VOICE -> SystemScreens.open(activity, Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
        HomeNotice.BACKGROUND_LOCATION -> background.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
    }
}
