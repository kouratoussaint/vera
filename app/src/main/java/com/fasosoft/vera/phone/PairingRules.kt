package com.fasosoft.vera.phone

import com.fasosoft.vera.core.sync.SyncFailure
import com.fasosoft.vera.core.sync.SyncProtocol

/**
 * Règles de l'association (v0.69, protocole 2, ADR 0042) : à l'arrêt seulement, trois téléphones
 * au plus, QR code valable deux minutes. Un téléphone déjà associé se relie toujours (lecture seule
 * en roulant).
 */
object PairingRules {
    /** Ce qui empêche d'afficher un QR code maintenant, ou rien. */
    fun blocked(phones: List<PairedPhone>, moving: Boolean): SyncFailure? = when {
        moving -> SyncFailure.MOVING
        phones.count { !it.pending } >= SyncProtocol.MAX_PHONES -> SyncFailure.FULL
        else -> null
    }

    /** Refus d'une liaison qui arrive pour [pairId], ou rien si elle peut continuer. */
    fun check(phones: List<PairedPhone>, pairId: String, nowSeconds: Long, moving: Boolean): SyncFailure? {
        val phone = phones.firstOrNull { it.pairId == pairId } ?: return null
        return when {
            !phone.pending -> null
            phone.expiresAt in 1 until nowSeconds -> SyncFailure.EXPIRED
            else -> blocked(phones, moving)
        }
    }

    /** Secondes restantes d'un QR code (0 s'il a expiré). */
    fun remaining(expiresAt: Long, nowSeconds: Long): Long = (expiresAt - nowSeconds).coerceAtLeast(0)
}
