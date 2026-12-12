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
}

class SyncException(val reason: SyncFailure, cause: Throwable? = null) : IOException(reason.name, cause)
