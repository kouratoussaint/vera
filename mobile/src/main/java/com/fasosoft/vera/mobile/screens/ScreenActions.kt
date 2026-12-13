package com.fasosoft.vera.mobile.screens

import android.content.Intent
import com.fasosoft.vera.mobile.pairing.LinkWatch
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Tab

/** Ce que les écrans demandent à l'activité : changer d'onglet, jouer un son, afficher un message. */
internal interface ScreenActions {
    fun go(tab: Tab)

    fun play(sound: Sound)

    fun toast(text: CharSequence)

    /** La liaison avec la Vera associée. */
    val link: LinkWatch

    /** Oublie la Vera associée et retourne à l'association par QR code. */
    fun forgetVera()

    /** Ouvre un écran de saisie ; à son retour, son message s'affiche et l'écran se redessine. */
    fun open(intent: Intent)

    /** Redessine l'écran ouvert (après un changement mis dans la file). */
    fun refresh()

    /** Redessine toute l'appli après un changement du mode nuit. */
    fun restyle()

    /** Demande l'autorisation des notifications (Android 13 et plus) pour les rappels. */
    fun askNotifications()
}
