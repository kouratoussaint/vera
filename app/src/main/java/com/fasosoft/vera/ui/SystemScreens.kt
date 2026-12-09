package com.fasosoft.vera.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.core.content.ContextCompat

/** Ouverture des écrans du système (réglages vocaux, GPS) et autorisation des notifications. */
object SystemScreens {
    const val TTS_SETTINGS = "com.android.settings.TTS_SETTINGS"

    /** Ouvre [intent], ou les réglages généraux si l'appareil n'a pas cet écran (fréquent sur autoradio). */
    fun open(activity: ComponentActivity, intent: Intent) {
        try {
            activity.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            activity.startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    fun askNotifications(activity: ComponentActivity, launcher: ActivityResultLauncher<String>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
