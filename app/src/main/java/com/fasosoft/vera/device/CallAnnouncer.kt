package com.fasosoft.vera.device

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.feature.assistant.DeviceSpeech
import com.fasosoft.vera.feature.assistant.PhoneCommands
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.support.DiagnosticLog

/**
 * Appels entrants annoncés à voix haute (v0.37) : « Moussa t'appelle. Dis : Vera, décroche. » Le
 * nom vient du répertoire en mémoire, sinon Vera dit le numéro. Ni nom ni numéro au journal.
 */
object CallAnnouncer {
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private var ringing = false
    private var watched: Autoradio? = null

    @Volatile private var number: String? = null

    /** Suit l'état du téléphone ; appelé une fois, avant la liaison au service. */
    fun watch(context: Context, radio: Autoradio) {
        if (watched === radio) return
        watched = radio
        val app = context.applicationContext
        radio.listen { module, code, ints, strings ->
            if (module == Autoradio.BT && code == Syu.U_PHONE_NUMBER) number = Syu.text(strings)
            if (module == Autoradio.BT && code == Syu.U_PHONE_STATE) handler.post { state(app, ints?.firstOrNull()) }
        }
    }

    private fun state(context: Context, state: Int?) {
        val ring = state == Syu.PHONE_RING
        // Le numéro arrive souvent juste après la sonnerie : on lui laisse un instant
        if (ring && !ringing) handler.postDelayed({ announce(context) }, NUMBER_WAIT_MS)
        if (!ring) handler.removeCallbacksAndMessages(null)
        if (state != null && state < Syu.PHONE_DIALING) number = null
        ringing = ring
    }

    private fun announce(context: Context) {
        // v0.39 : réglage « Annoncer les appels entrants » (Son), actif par défaut
        if (!ringing || !VeraPreferences(context).announceCalls) return
        val speech = DeviceSpeech.french
        val caller = number?.filter(Char::isDigit)?.takeIf { it.isNotEmpty() }
        val name = caller?.let(PhoneBook::nameFor)
        val text = when {
            name != null -> speech.say("appelEntrantNom", "nom" to name)
            caller != null -> speech.say("appelEntrantNumero", "numero" to PhoneCommands.spoken(caller))
            else -> speech.say("appelEntrant")
        }
        DiagnosticLog.info(Area.APP, "Téléphone : appel entrant annoncé (contact connu : ${name != null})")
        VeraService.say(context, text)
    }

    private const val NUMBER_WAIT_MS = 1_200L
}
