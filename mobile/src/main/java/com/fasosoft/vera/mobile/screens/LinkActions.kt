package com.fasosoft.vera.mobile.screens

import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.pairing.LinkState

/** Ce que font les boutons de la liaison (bandeau, Réglages, pastille de l'accueil) selon l'état (0.8). */
internal object LinkActions {
    /** Le bouton qui va avec un état : réessayer, associer de nouveau, activer le Bluetooth. */
    fun label(state: LinkState) = when (state) {
        LinkState.FORGOTTEN -> R.string.banner_pair_again
        LinkState.BLUETOOTH_OFF -> R.string.bluetooth_turn_on
        else -> R.string.banner_retry
    }

    /** Synchroniser, ou d'abord activer le Bluetooth s'il est désactivé. */
    fun sync(actions: ScreenActions) {
        val link = actions.link
        if (link.state == LinkState.BLUETOOTH_OFF) link.turnOnBluetooth() else link.check(asked = true)
    }
}
