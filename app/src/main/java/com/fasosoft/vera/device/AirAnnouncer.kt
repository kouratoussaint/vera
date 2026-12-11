package com.fasosoft.vera.device

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.fasosoft.vera.core.support.AirState
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.CanAir
import com.fasosoft.vera.core.support.CanAirChanges
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.support.DiagnosticLog

/**
 * Changements de la clim annoncés à voix haute (v0.54), si le conducteur l'a demandé (réglage
 * « Annoncer les changements de la clim », désactivé par défaut). Vera attend que la molette
 * s'arrête ([SETTLE_MS]) puis dit seulement ce qui a changé. Lecture seule, comme [CarCan].
 */
object AirAnnouncer {
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private val AIR_CODES = setOf(
        CanAir.POWER, CanAir.AC, CanAir.RECYCLE, CanAir.AUTO, CanAir.REAR_DEFROST, CanAir.WINDSHIELD, CanAir.FACE,
        CanAir.FEET, CanAir.FAN, CanAir.TEMP_LEFT, CanAir.FRONT_DEFROST,
    )
    private var watched: Autoradio? = null
    private var last: AirState? = null
    private var settle: Runnable? = null

    /** Suit le boîtier CAN ; appelé une fois, avec les autres suivis de l'autoradio. */
    fun watch(context: Context, radio: Autoradio) {
        if (watched === radio) return
        watched = radio
        val app = context.applicationContext
        val check = Runnable { check(app) }
        settle = check
        radio.listen { module, code, _, _ ->
            if (module == Autoradio.CANBUS && code in AIR_CODES) {
                handler.removeCallbacks(check)
                handler.postDelayed(check, SETTLE_MS)
            }
        }
    }

    private fun check(context: Context) {
        val now = CanAir.read(CarCan.values.value)
        val text = CanAirChanges.spoken(last, now)
        last = now
        if (text == null || !VeraPreferences(context).announceAir) return
        DiagnosticLog.info(Area.APP, "Clim : changement annoncé")
        VeraService.say(context, text)
    }

    private const val SETTLE_MS = 2_000L
}
