package com.fasosoft.vera.core.sync

/** Motifs du message « refused » (en clair, avant les clés) et leur sens pour le téléphone. */
internal object Refusals {
    fun failureOf(reason: String) = when (reason) {
        Handshake.REFUSED_VERSION -> SyncFailure.VERSION
        Handshake.REFUSED_UNKNOWN -> SyncFailure.UNKNOWN_PHONE
        Handshake.REFUSED_EXPIRED -> SyncFailure.EXPIRED
        Handshake.REFUSED_MOVING -> SyncFailure.MOVING
        Handshake.REFUSED_FULL -> SyncFailure.FULL
        else -> SyncFailure.PROTOCOL
    }

    fun reasonOf(failure: SyncFailure) = when (failure) {
        SyncFailure.EXPIRED -> Handshake.REFUSED_EXPIRED
        SyncFailure.MOVING -> Handshake.REFUSED_MOVING
        SyncFailure.FULL -> Handshake.REFUSED_FULL
        else -> Handshake.REFUSED_UNKNOWN
    }
}
