package com.fasosoft.vera.core.sync

import java.security.MessageDigest
import java.util.Base64

/** Une sauvegarde de Vera, **déjà chiffrée** par son mot de passe : nom, contenu, heure de création (ms). */
class BackupBlob(val name: String, val bytes: ByteArray, val createdAt: Long) {
    val sha256: String = BackupTransfer.sha256(bytes)

    fun info(): SyncMessage.BackupInfo = SyncMessage.BackupInfo(
        available = true,
        name = name,
        size = bytes.size.toLong(),
        sha256 = sha256,
        createdAt = createdAt,
        chunkSize = BackupTransfer.CHUNK,
        chunks = BackupTransfer.chunks(bytes.size.toLong()),
    )

    /** Morceau [index] : [BackupTransfer.CHUNK] octets au plus, en Base64. */
    fun chunk(index: Int): SyncMessage.Chunk {
        val start = index * BackupTransfer.CHUNK
        val end = minOf(bytes.size, start + BackupTransfer.CHUNK)
        return SyncMessage.Chunk(sha256, index, Base64.getEncoder().encodeToString(bytes.copyOfRange(start, end)))
    }
}

/**
 * Protocole 5 (ADR 0045) : la sauvegarde chiffrée de Vera en morceaux sur la liaison. Vera ne
 * l'ouvre jamais pour le téléphone (elle reste chiffrée par le mot de passe du conducteur) ; le
 * téléphone la garde et peut la rendre à Vera pour une restauration.
 */
object BackupTransfer {
    /** Taille d'un morceau : 128 Kio, environ 171 000 caractères une fois en Base64 (trame de 256 Kio). */
    const val CHUNK = 128 * 1024

    /** Plus grosse sauvegarde acceptée, dans un sens comme dans l'autre. */
    const val MAX_SIZE = 64L * 1024 * 1024

    /** Motifs de refus. */
    const val NO_PASSWORD = "mot-de-passe"
    const val TOO_BIG = "taille"
    const val BROKEN = "abimee"
    const val NOT_BACKUP = "pas-une-sauvegarde"
    const val FAILED = "echec"

    fun chunks(size: Long): Int = ((size + CHUNK - 1) / CHUNK).toInt()

    fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /**
     * Côté Vera : réponse à [pull] avec [blob] (ou rien et [reason]). Les morceaux sont produits au fur et
     * à mesure de l'envoi, à partir de `pull.from`, sauf si le téléphone l'a déjà.
     */
    fun answer(pull: SyncMessage.BackupPull, blob: BackupBlob?, reason: String = NO_PASSWORD): Sequence<SyncMessage> {
        val info = blob?.info()
        return when {
            blob == null || info == null -> sequenceOf(SyncMessage.BackupInfo(false, reason))
            pull.known == blob.sha256 -> sequenceOf(info.copy(upToDate = true))
            else -> {
                val first = if (pull.partial == blob.sha256) pull.from.coerceIn(0, info.chunks) else 0
                sequenceOf<SyncMessage>(info) + (first until info.chunks).asSequence().map(blob::chunk)
            }
        }
    }
}
