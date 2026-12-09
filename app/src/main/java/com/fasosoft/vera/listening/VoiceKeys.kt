package com.fasosoft.vera.listening

import android.view.KeyEvent

/**
 * Touches qui ouvrent l'écoute (F06) : bouton « voix » ou « recherche » de la commande au volant,
 * quand l'autoradio les transmet à l'appli au premier plan.
 */
object VoiceKeys {
    private val keys = setOf(KeyEvent.KEYCODE_VOICE_ASSIST, KeyEvent.KEYCODE_SEARCH, KeyEvent.KEYCODE_ASSIST)

    fun isVoiceKey(keyCode: Int): Boolean = keyCode in keys
}
