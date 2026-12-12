package com.fasosoft.vera.core.sync

import java.io.IOException

/** Pourquoi une liaison a échoué ou a été coupée. */
enum class SyncFailure {
    /** L'autre côté a fermé la liaison. */
    CLOSED,

    /** Message illisible ou inattendu. */
    PROTOCOL,

    /** Trame plus grande que [SyncProtocol.MAX_FRAME]. */
    TOO_LARGE,

    /** Clé différente : le téléphone n'a pas le bon secret (ou la trame a été modifiée). */
    BAD_KEY,

    /** Trame rejouée ou dans le désordre. */
    REPLAY,

    /** Téléphone inconnu de Vera (jamais associé, ou retiré). */
    UNKNOWN_PHONE,

    /** Versions du protocole différentes. */
    VERSION,

    /** Protocole 2 : QR code d'association expiré (plus de 2 minutes). */
    EXPIRED,

    /** Protocole 2 : association refusée, la voiture roule. */
    MOVING,

    /** Protocole 2 : déjà [SyncProtocol.MAX_PHONES] téléphones associés. */
    FULL,

    /** Protocole 2 : le conducteur a répondu « Non », ou les codes à 6 chiffres diffèrent. */
    DECLINED,
}

class SyncException(val reason: SyncFailure, cause: Throwable? = null) : IOException(reason.name, cause)

/** Coupe l'échange avec [reason] (v0.72 : une seule façon de le faire, pour les fonctions de la liaison). */
internal fun fail(reason: SyncFailure = SyncFailure.PROTOCOL): Nothing = throw SyncException(reason)

/** Message suivant, du type attendu ; sinon l'échange est coupé ([SyncFailure.PROTOCOL]). */
internal inline fun <reified T : SyncMessage> SecureLink.expect(): T = receive() as? T ?: fail()
