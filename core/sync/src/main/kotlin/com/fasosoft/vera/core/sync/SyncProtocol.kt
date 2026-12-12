package com.fasosoft.vera.core.sync

/**
 * Constantes de la liaison entre Vera et Vera Mobile (ADR 0041, 0042) : Bluetooth classique (RFCOMM),
 * sans internet ni serveur. Protocole 2 : un seul canal, sans appairage Android ; la sécurité vient
 * du secret du QR code, du chiffrement et du code à 6 chiffres confirmé par le conducteur.
 * Protocole 3 (ADR 0043) : données de Vera copiées sur le téléphone ([SyncMessage.Pull]).
 */
object SyncProtocol {
    /** Version du protocole parlée par cette version de `core:sync` (4 : changements, ADR 0044). */
    const val VERSION = 4

    /**
     * Plus ancienne version acceptée par Vera : un téléphone au protocole 2 se relie toujours (sans
     * les données) ; en dessous, il est refusé avec le motif « version ».
     */
    const val MIN_VERSION = 2

    /** Version du format du QR code (`v=`), qui ne change pas avec le protocole 3. */
    const val QR_VERSION = 2

    /** Le canal de Vera (protocole 2) : RFCOMM sans appairage Android. */
    const val UUID_OPEN = "5f1c2a6e-7a0b-4d3e-9c41-56657261310a"

    /**
     * Canal avec appairage Android du protocole 1 : Vera ne l'écoute plus depuis le protocole 2
     * (un seul canal gardé). Constante laissée pour l'appli du téléphone tant qu'elle s'en sert.
     */
    const val UUID_PAIRED = "5f1c2a6e-7a0b-4d3e-9c41-56657261310b"

    /** Durée de validité d'un QR code d'association, en secondes. */
    const val PAIRING_SECONDS = 120L

    /** Téléphones associés au plus. */
    const val MAX_PHONES = 3

    /** Nom du service tel qu'Android l'annonce aux autres appareils. */
    const val SERVICE_NAME = "Vera"

    /** Plus grande trame acceptée, en octets : au-delà, la liaison est coupée. */
    const val MAX_FRAME = 256 * 1024

    /** Nonces de la poignée de main et secret du QR code, en octets. */
    const val NONCE_BYTES = 16
    const val SECRET_BYTES = 32
}
