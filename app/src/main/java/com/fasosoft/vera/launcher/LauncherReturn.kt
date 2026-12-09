package com.fasosoft.vera.launcher

import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import com.fasosoft.vera.feature.launcher.ReturnHomeTimer
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.AppForeground
import kotlinx.coroutines.delay

/**
 * « Revenir à l'accueil après 30 s d'arrêt sur une autre appli » : suivi par le service de Vera,
 * seulement quand Vera est l'écran d'accueil et que le conducteur l'a activé.
 */
object LauncherReturn {
    private const val TICK_MS = 5_000L

    suspend fun watch(context: Context) {
        val timer = ReturnHomeTimer()
        val store = LauncherStore(context)
        val power = context.getSystemService(PowerManager::class.java)
        while (true) {
            delay(TICK_MS)
            val enabled = store.config.returnHome && LauncherMode.enabled(context)
            val otherApp = !AppForeground.visible && power?.isInteractive == true
            if (timer.update(SystemClock.elapsedRealtime(), enabled, otherApp, VeraState.speed.value.speedKmh)) {
                try {
                    LauncherActivity.open(context)
                } catch (_: RuntimeException) {
                    // Android refuse parfois d'ouvrir un écran depuis l'arrière-plan : on réessaiera au prochain arrêt
                }
            }
        }
    }
}
