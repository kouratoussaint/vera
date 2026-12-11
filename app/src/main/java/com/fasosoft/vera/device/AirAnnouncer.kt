package com.fasosoft.vera.device

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.fasosoft.vera.core.support.AirChanges
import com.fasosoft.vera.core.support.AirState
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.CanAir
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.support.DiagnosticLog

/**
 * v0.54 : Vera annonce les changements de la clim (réglage « Annoncer les changements de la clim »,
 * dans Son, désactivé par défaut ; à la voix « annonce la clim »). Elle attend que les molettes
 * soient posées depuis [STABLE_MS] pour ne dire que l'état final (« Ventilation 3. »). Le premier
 * état reçu après le démarrage n'est pas annoncé. Lecture seule : rien n'est envoyé au boîtier.
 */
object AirAnnouncer {
    private const val STABLE_MS = 2_500L
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private var watched: Autoradio? = null
    private var said: AirState? = null

    /** Suit le boîtier CAN ; appelé une fois, après [CarCan.watch]. */
    fun watch(context: Context, radio: Autoradio) {
        if (watched === radio) return
        watched = radio
        val app = context.applicationContext
        val check = Runnable { check(app) }
        radio.listen { module, code, _, _ ->
            if (module == Autoradio.CANBUS && code in CanAir.AIR_CODES) {
                handler.removeCallbacks(check)
                handler.postDelayed(check, STABLE_MS)
            }
        }
    }

    private fun check(context: Context) {
        val state = CanAir.read(CarCan.values.value) ?: return
        val before = said
        said = state
        val text = before?.takeIf { VeraPreferences(context).announceAir }?.let { AirChanges.describe(it, state) }
        if (text != null) {
            DiagnosticLog.info(Area.APP, "Clim : changement annoncé")
            VeraService.say(context, text)
        }
    }
}
