package com.fasosoft.vera.core.sync

/**
 * Constantes de la liaison entre Vera et Vera Mobile (ADR 0041) : Bluetooth classique (RFCOMM),
 * sans internet ni serveur. Deux canaux : l'un sans appairage Android (la sécurité vient alors
 * du secret du QR code), l'autre avec, en repli si le premier est refusé par l'autoradio.
 */
object SyncProtocol {
    /** Version du protocole : un téléphone d'une autre version est refusé, avec la raison. */
    const val VERSION = 1

    /** Canal sans appairage Android (essayé en premier). */
    const val UUID_OPEN = "5f1c2a6e-7a0b-4d3e-9c41-56657261310a"

    /** Canal avec appairage Android (repli). */
    const val UUID_PAIRED = "5f1c2a6e-7a0b-4d3e-9c41-56657261310b"

    /** Nom du service tel qu'Android l'annonce aux autres appareils. */
    const val SERVICE_NAME = "Vera"

    /** Plus grande trame acceptée, en octets : au-delà, la liaison est coupée. */
    const val MAX_FRAME = 256 * 1024

    /** Nonces de la poignée de main et secret du QR code, en octets. */
    const val NONCE_BYTES = 16
    const val SECRET_BYTES = 32
}
