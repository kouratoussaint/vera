package com.fasosoft.vera.core.sync

import java.io.ByteArrayOutputStream
import java.util.Base64

/**
 * Protocole 5, côté Vera : une sauvegarde rendue par le téléphone, morceau par morceau. [push] ouvre
 * l'envoi (ou le refuse), [chunk] renvoie la réponse finale au dernier morceau (rien avant). [check]
 * vérifie que c'est bien une sauvegarde de Vera ; [store] la garde, et renvoie le motif d'un échec.
 */
class BackupReceiver(
    private val check: (ByteArray) -> Boolean,
    private val store: (name: String, bytes: ByteArray) -> String?,
) {
    private var expected: SyncMessage.BackupPush? = null
    private var bytes = ByteArrayOutputStream()
    private var next = 0

    fun push(push: SyncMessage.BackupPush): SyncMessage.BackupStored {
        expected = null
        bytes = ByteArrayOutputStream()
        next = 0
        if (push.size <= 0 || push.size > BackupTransfer.MAX_SIZE) {
            return SyncMessage.BackupStored(false, BackupTransfer.TOO_BIG)
        }
        expected = push
        return SyncMessage.BackupStored(true)
    }

    fun chunk(chunk: SyncMessage.Chunk): SyncMessage.BackupStored? {
        val push = expected ?: fail()
        if (chunk.sha256 != push.sha256 || chunk.index != next) fail()
        bytes.write(Base64.getDecoder().decode(chunk.data))
        next++
        if (bytes.size() > push.size) fail(SyncFailure.TOO_LARGE)
        if (next < BackupTransfer.chunks(push.size)) return null
        expected = null
        val all = bytes.toByteArray()
        val reason = when {
            all.size.toLong() != push.size || BackupTransfer.sha256(all) != push.sha256 -> BackupTransfer.BROKEN
            !check(all) -> BackupTransfer.NOT_BACKUP
            else -> store(push.name, all)
        }
        return SyncMessage.BackupStored(reason == null, reason, if (reason == null) push.size else 0)
    }
}
