package com.fasosoft.vera.mobile.remote

import android.content.Context
import androidx.annotation.VisibleForTesting
import com.fasosoft.vera.core.support.BackupError
import com.fasosoft.vera.core.support.BackupException
import com.fasosoft.vera.core.support.BackupFormat
import com.fasosoft.vera.core.sync.BackupDownload
import com.fasosoft.vera.core.sync.BackupTransfer
import com.fasosoft.vera.core.sync.SyncMessage
import com.fasosoft.vera.mobile.backup.BackupStore
import com.fasosoft.vera.mobile.data.CopyStore
import java.io.IOException
import java.time.Instant

/** Ce qu'a donné la lecture de la sauvegarde sur Drive. */
internal enum class RemoteResult {
    /** Données de Vera mises à jour depuis Drive. */
    UPDATED,

    /** Sauvegarde gardée, mais la copie du téléphone était déjà aussi récente. */
    ALREADY,

    /** Sauvegarde gardée, sans copie pour le téléphone dedans : Vera à mettre à jour. */
    NO_COPY,
    NO_BACKUP,
    NEED_PASSWORD,
    WRONG_PASSWORD,
    OFFLINE,

    /** La sauvegarde contient ce que cette version du téléphone ne sait pas encore lire. */
    UPDATE_PHONE,
}

/**
 * Lecture à distance (lot M4) : la sauvegarde la plus récente de Vera sur Drive est téléchargée,
 * déchiffrée sur le téléphone avec le mot de passe de sauvegarde, gardée comme copie de la sauvegarde
 * (« Rendre à Vera » marche), puis sa copie pour le téléphone remplace celle du téléphone si elle est
 * plus récente. Hors du fil principal.
 */
internal object RemoteRead {
    fun run(context: Context, typed: CharArray?, remember: Boolean): RemoteResult = try {
        val password = typed ?: DriveAccount.password(context)
        val file = DriveRemote.latest(context)
        when {
            file == null -> RemoteResult.NO_BACKUP
            password == null -> RemoteResult.NEED_PASSWORD
            else -> open(context, file.name, file.modified, DriveRemote.download(context, file), password).also {
                if (typed != null &&
                    remember &&
                    it != RemoteResult.WRONG_PASSWORD
                ) {
                    DriveAccount.rememberPassword(context, typed)
                }
            }
        }
    } catch (_: IOException) {
        RemoteResult.OFFLINE
    }

    @VisibleForTesting
    internal fun open(
        context: Context,
        name: String,
        modified: String,
        bytes: ByteArray,
        password: CharArray,
    ): RemoteResult {
        val files = try {
            BackupFormat.decrypt(bytes, password).first
        } catch (error: BackupException) {
            if (error.reason == BackupError.WRONG_PASSWORD_OR_DAMAGED) DriveAccount.forgetPassword(context)
            return failed(error.reason)
        }
        return found(context, files, name, modified, bytes)
    }

    /** Sauvegarde illisible : mot de passe faux, ou contenu que ce téléphone ne connaît pas encore. */
    private fun failed(reason: BackupError) = when (reason) {
        BackupError.UNSAFE_CONTENT -> RemoteResult.UPDATE_PHONE
        else -> RemoteResult.WRONG_PASSWORD
    }

    private fun found(
        context: Context,
        files: Map<String, ByteArray>,
        name: String,
        modified: String,
        bytes: ByteArray,
    ): RemoteResult {
        keep(context, name, modified, bytes)
        val remote = RemoteCopy.read(files)
        val newer = remote != null && RemoteCopy.newer(remote, CopyStore.copy(context))
        if (newer && remote != null) CopyStore.replace(context, remote, System.currentTimeMillis())
        return when {
            remote == null -> RemoteResult.NO_COPY
            newer -> RemoteResult.UPDATED
            else -> RemoteResult.ALREADY
        }
    }

    /** La sauvegarde lue devient aussi la copie de la sauvegarde (« Rendre à Vera »). */
    private fun keep(context: Context, name: String, modified: String, bytes: ByteArray) {
        val now = System.currentTimeMillis()
        val created = runCatching { Instant.parse(modified).toEpochMilli() }.getOrDefault(now)
        val info = SyncMessage.BackupInfo(
            true,
            name = name,
            size = bytes.size.toLong(),
            sha256 = BackupTransfer.sha256(bytes),
            createdAt = created,
        )
        BackupStore.store(context, BackupDownload.Complete(info, bytes), now)
        DriveHistory.read(context, name, now)
    }
}
