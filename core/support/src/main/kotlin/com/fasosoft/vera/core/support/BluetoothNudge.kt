package com.fasosoft.vera.core.support

import java.time.LocalDate

/**
 * v0.73 : un téléphone est associé (Vera Mobile) mais le Bluetooth de l'autoradio est coupé, donc
 * le téléphone ne peut pas se relier. Vera le dit une fois par jour au plus, et seulement quand le
 * Bluetooth est coupé depuis [GRACE_MS] : au démarrage de l'autoradio, il s'allume parfois en retard.
 * Sans Android ; rien de personnel.
 */
object BluetoothNudge {
    /** Délai avant de parler : le Bluetooth doit être resté coupé tout ce temps. */
    const val GRACE_MS = 60_000L

    /** Phrase dite par Vera ; « allume le Bluetooth » est une commande qu'elle comprend déjà. */
    const val SENTENCE = "Ton téléphone est associé, mais le Bluetooth de l'autoradio est coupé : " +
        "il ne peut pas se relier. Dis : Vera, allume le Bluetooth."

    /**
     * Vrai s'il faut le dire maintenant (le rappel étant actif dans les réglages) : au moins un
     * téléphone associé, Bluetooth coupé depuis [offSinceMs] (null : allumé) pendant [GRACE_MS], et
     * pas encore dit [today].
     */
    fun due(phones: Int, offSinceMs: Long?, nowMs: Long, lastReminded: LocalDate?, today: LocalDate): Boolean =
        phones > 0 && offSinceMs != null && nowMs - offSinceMs >= GRACE_MS && lastReminded != today
}
