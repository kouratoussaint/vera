package com.fasosoft.vera.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Lance Vera quand l'appareil a fini de démarrer, ou après une mise à jour de l'appli. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            QUICKBOOT_POWERON,
            -> VeraService.startInBackground(context)
        }
    }

    private companion object {
        /** Variante utilisée par certains autoradios et téléphones au démarrage rapide. */
        const val QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
    }
}
