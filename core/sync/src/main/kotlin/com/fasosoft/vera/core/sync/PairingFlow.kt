package com.fasosoft.vera.core.sync

/**
 * Fin de l'association (protocole 2, ADR 0042), juste après « welcome » avec `pairing` : le
 * téléphone envoie « confirm » avec le code à 6 chiffres qu'il affiche, le conducteur répond sur
 * l'autoradio, Vera renvoie « paired ». L'association n'est enregistrée qu'après le « Oui » du
 * conducteur ; les clés de séance restent celles de la liaison (neuves à chaque liaison).
 */
object PairingFlow {
    /** Le conducteur a répondu « Non ». */
    const val DECLINED = "non"

    /** Le code reçu ne correspond pas à celui de la séance. */
    const val WRONG_CODE = "code"

    /** La voiture s'est mise à rouler pendant l'association. */
    const val MOVING = "roule"

    /** Pas de réponse du conducteur à temps. */
    const val TIMEOUT = "delai"

    /**
     * Côté Vera : attend « confirm », vérifie le code, puis [decide] (bloquant) donne la réponse du
     * conducteur : rien pour « Oui », sinon le motif du refus. Renvoie vrai si l'association est faite.
     */
    fun vera(link: SecureLink, decide: () -> String?): Boolean {
        val confirm = link.receive() as? SyncMessage.Confirm ?: throw SyncException(SyncFailure.PROTOCOL)
        val reason = if (confirm.code != link.confirmCode) WRONG_CODE else decide()
        link.send(SyncMessage.Paired(reason == null, reason))
        return reason == null
    }

    /** Côté téléphone, une fois le code accepté par son utilisateur : « confirm », puis la réponse de Vera. */
    fun phone(link: SecureLink): SyncMessage.Paired {
        link.send(SyncMessage.Confirm(link.confirmCode))
        val paired = link.receive() as? SyncMessage.Paired ?: throw SyncException(SyncFailure.PROTOCOL)
        if (!paired.accepted) throw SyncException(failure(paired.reason))
        return paired
    }

    private fun failure(reason: String?) = when (reason) {
        MOVING -> SyncFailure.MOVING
        else -> SyncFailure.DECLINED
    }
}
