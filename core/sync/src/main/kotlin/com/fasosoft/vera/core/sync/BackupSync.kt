package com.fasosoft.vera.core.sync

import java.io.ByteArrayOutputStream
import java.util.Base64

/** Ce qu'une demande de sauvegarde a donné au téléphone. */
sealed interface BackupDownload {
    /** Pas de sauvegarde sur Vera ([reason] : [BackupTransfer.NO_PASSWORD]…). */
    data class Unavailable(val reason: String?) : BackupDownload

    /** Le téléphone a déjà la dernière. */
    data class UpToDate(val info: SyncMessage.BackupInfo) : BackupDownload

    /** Reçue en entier et vérifiée (empreinte). */
    class Complete(val info: SyncMessage.BackupInfo, val bytes: ByteArray) : BackupDownload

    /** Liaison coupée en route : reprendre avec [BackupSync.download] et ce [partial]. */
    class Partial(val partial: BackupPartial) : BackupDownload
}

/** Morceaux déjà reçus d'une sauvegarde ([sha256]), à garder pour reprendre. */
class BackupPartial(val sha256: String, val bytes: ByteArray, val chunks: Int)

/** Protocole 5, côté téléphone : recevoir la sauvegarde de Vera, ou la lui rendre. */
object BackupSync {
    /** Premier protocole qui porte la sauvegarde. */
    const val VERSION_BACKUP = 5

    /**
     * Demande la sauvegarde ; [known] : empreinte de celle déjà gardée ; [partial] : reprise d'un envoi
     * coupé (ignorée si Vera a fait une autre sauvegarde entre-temps).
     */
    fun download(link: SecureLink, known: String? = null, partial: BackupPartial? = null): BackupDownload {
        if (link.protocol < VERSION_BACKUP) fail(SyncFailure.VERSION)
        link.send(SyncMessage.BackupPull(known, partial?.chunks ?: 0, partial?.sha256))
        val info = link.expect<SyncMessage.BackupInfo>()
        return when {
            !info.available -> BackupDownload.Unavailable(info.reason)
            info.upToDate -> BackupDownload.UpToDate(info)
            info.size > BackupTransfer.MAX_SIZE -> fail(SyncFailure.TOO_LARGE)
            else -> receive(link, info, partial?.takeIf { it.sha256 == info.sha256 })
        }
    }

    /** Rend une sauvegarde à Vera ; renvoie la réponse finale de Vera. */
    fun upload(link: SecureLink, name: String, bytes: ByteArray): SyncMessage.BackupStored {
        if (link.protocol < VERSION_BACKUP) fail(SyncFailure.VERSION)
        val blob = BackupBlob(name, bytes, 0)
        link.send(SyncMessage.BackupPush(name, bytes.size.toLong(), blob.sha256))
        val ready = link.expect<SyncMessage.BackupStored>()
        if (!ready.ok) return ready
        repeat(BackupTransfer.chunks(bytes.size.toLong())) { link.send(blob.chunk(it)) }
        return link.expect()
    }

    private fun receive(link: SecureLink, info: SyncMessage.BackupInfo, partial: BackupPartial?): BackupDownload {
        val bytes = ByteArrayOutputStream(info.size.toInt())
        partial?.let { bytes.write(it.bytes) }
        var next = partial?.chunks ?: 0
        try {
            while (next < info.chunks) {
                val chunk = link.expect<SyncMessage.Chunk>()
                if (chunk.sha256 != info.sha256 || chunk.index != next) fail()
                bytes.write(Base64.getDecoder().decode(chunk.data))
                next++
            }
        } catch (error: SyncException) {
            if (error.reason != SyncFailure.CLOSED) throw error
            return BackupDownload.Partial(BackupPartial(info.sha256, bytes.toByteArray(), next))
        }
        val all = bytes.toByteArray()
        if (BackupTransfer.sha256(all) != info.sha256) fail(SyncFailure.BAD_KEY)
        return BackupDownload.Complete(info, all)
    }
}
