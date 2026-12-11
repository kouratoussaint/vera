package com.fasosoft.vera.device

import android.content.Context

/** Mise à jour envoyée par l'autoradio : module, code, entiers et chaînes (déjà bornés). */
typealias UnitListener = (module: Int, code: Int, ints: IntArray?, strings: Array<String?>?) -> Unit

/**
 * Ce que Vera demande à l'autoradio (v0.41) : des commandes par module, les dernières valeurs
 * connues et les mises à jour. [SyuToolkit] le fait pour les autoradios FYT ; une version simulée
 * sert aux tests, sans autoradio. Son, radio, téléphone, appels annoncés et bloc musique ne parlent
 * qu'à [current].
 */
interface Autoradio {
    /** Vrai si l'autoradio répond. */
    val available: Boolean

    /** Relie Vera à l'autoradio, une fois. */
    fun connect(context: Context)

    /** Dernière valeur connue (premier entier) d'une mise à jour, ou null. */
    fun value(module: Int, code: Int): Int?

    /** Envoie une commande ; faux si l'autoradio ou le module manque. */
    fun cmd(module: Int, code: Int, ints: IntArray? = null, strings: Array<String>? = null): Boolean

    /** Ajoute un abonné aux mises à jour. */
    fun listen(listener: UnitListener)

    companion object {
        // Modules des autoradios FYT
        const val MAIN = 0
        const val RADIO = 1
        const val BT = 2
        const val SOUND = 4

        /** v0.48 : boîtier CAN (portes, clim), lu seulement. */
        const val CANBUS = 7

        /** Autoradio utilisé par Vera ; les tests le remplacent par une version simulée. */
        @Volatile
        var current: Autoradio = SyuToolkit
    }
}

/**
 * Relie Vera à l'autoradio : d'abord les suivis (répertoire, appels annoncés, bloc musique), puis la
 * liaison, pour ne perdre aucune mise à jour envoyée à l'arrivée.
 */
fun Autoradio.start(context: Context) {
    PhoneBook.watch(this) // v0.34 : répertoire du téléphone, en mémoire
    CallAnnouncer.watch(context, this) // v0.37 : appels entrants annoncés
    UnitMedia.watch(this) // v0.37 : radio et musique du téléphone dans le bloc musique
    CarCan.watch(this) // v0.48 : boîtier CAN, en lecture seule (relevé, clim)
    AirAnnouncer.watch(context, this) // v0.54 : changements de la clim annoncés (réglage)
    connect(context)
}
