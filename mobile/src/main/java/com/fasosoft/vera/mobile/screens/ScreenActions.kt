package com.fasosoft.vera.mobile.screens

import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Tab

/** Ce qu'un écran peut demander à l'appli : changer d'onglet, jouer un son, montrer un message. */
internal interface ScreenActions {
    fun go(tab: Tab)

    fun play(sound: Sound)

    fun toast(text: CharSequence)
}
