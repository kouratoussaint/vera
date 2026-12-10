package com.fasosoft.vera.listening

import android.view.KeyEvent

/**
 * Touches qui ouvrent l'écoute (F06) : bouton « voix » ou « recherche » de la commande au volant,
 * quand l'autoradio les transmet à l'appli au premier plan.
 */
object VoiceKeys {
    private val keys = setOf(KeyEvent.KEYCODE_VOICE_ASSIST, KeyEvent.KEYCODE_SEARCH, KeyEvent.KEYCODE_ASSIST)

    /** Appui long : finit la conversation (v0.17). */
    const val LONG_PRESS_MS = 800L

    fun isVoiceKey(keyCode: Int): Boolean = keyCode in keys

    /** Vrai si la touche relâchée ([event] ACTION_UP) a été tenue au moins [LONG_PRESS_MS]. */
    fun isLongPress(event: KeyEvent): Boolean = event.eventTime - event.downTime >= LONG_PRESS_MS
}
