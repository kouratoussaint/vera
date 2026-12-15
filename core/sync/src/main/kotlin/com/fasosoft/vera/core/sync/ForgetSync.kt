package com.fasosoft.vera.core.sync

/**
 * Protocole 6 (demande 3 de « Dev Vera Mobile », ADR 0048), côté téléphone : « Oublier cette Vera »
 * demande à Vera de retirer l'association de ce téléphone (place libérée, secret effacé, changements
 * en attente abandonnés). Vera répond puis ferme la liaison.
 */
object ForgetSync {
    /** Premier protocole qui porte `forget`. */
    const val VERSION_FORGET = 6

    /**
     * Vrai si Vera a retiré l'association. Une séance en dessous du protocole 6 n'envoie rien et
     * renvoie faux : le téléphone dit alors de retirer le téléphone sur Vera.
     */
    fun phone(link: SecureLink): Boolean {
        if (link.protocol < VERSION_FORGET) return false
        link.send(SyncMessage.Forget)
        return link.expect<SyncMessage.Forgotten>().ok
    }
}
