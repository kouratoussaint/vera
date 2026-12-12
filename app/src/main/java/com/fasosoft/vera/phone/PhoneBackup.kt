package com.fasosoft.vera.phone

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.edit
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.BackupFiles
import com.fasosoft.vera.core.support.BackupFormat
import com.fasosoft.vera.core.sync.BackupBlob
import com.fasosoft.vera.core.sync.BackupReceiver
import com.fasosoft.vera.core.sync.BackupTransfer
import com.fasosoft.vera.core.sync.SyncMessage
import com.fasosoft.vera.support.BackupActivity
import com.fasosoft.vera.support.BackupKeys
import com.fasosoft.vera.support.Backups
import com.fasosoft.vera.support.DiagnosticLog
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.runBlocking

/**
 * v0.72 (protocole 5, ADR 0045) : la sauvegarde **chiffrée** de Vera copiée sur le téléphone, et rendue
 * par le téléphone pour une restauration. Vera garde la copie préparée pour le téléphone 20 heures
 * (la même empreinte permet de reprendre un envoi coupé) ; une sauvegarde rendue attend dans les
 * fichiers de Vera, et une notification ouvre l'écran Sauvegarde, qui demande le mot de passe.
 */
internal object PhoneBackup {
    private const val DIR = "telephone"
    private const val PREPARED = "sauvegarde-pour-le-telephone.vera"
    private const val PREFS = "vera-telephone-sauvegarde"
    private const val KEY_NAME = "nom"
    private const val KEY_AT = "heure"
    private const val FRESH_MS = 20 * 60 * 60 * 1_000L
    private const val CHANNEL = "telephone"
    private const val NOTIFICATION = 35
    private const val KEEP = 3
    private val SAFE = Regex("^[A-Za-z0-9._-]{1,80}$")
    private val lock = Any()

    /** Réponse à une demande de sauvegarde ; sans mot de passe choisi, pas de sauvegarde. */
    fun answer(context: Context, pull: SyncMessage.BackupPull): Sequence<SyncMessage> {
        val blob = synchronized(lock) { prepared(context) }
        if (blob != null && pull.known != blob.sha256) {
            DiagnosticLog.info(
                Area.TELEPHONE,
                "Téléphone : sauvegarde chiffrée envoyée (à partir du morceau ${pull.from})",
            )
        }
        return BackupTransfer.answer(pull, blob)
    }

    fun receiver(context: Context) = BackupReceiver(BackupFormat::looksLike) { name, bytes ->
        store(context, name, bytes)
    }

    /** La sauvegarde préparée pour le téléphone : celle de moins de 20 h, sinon une neuve. */
    private fun prepared(context: Context): BackupBlob? = when {
        !BackupKeys.isSet(context) -> null
        else -> cached(context) ?: fresh(context)
    }

    private fun cached(context: Context): BackupBlob? {
        val file = File(File(context.cacheDir, DIR), PREPARED)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val at = prefs.getLong(KEY_AT, 0)
        return if (file.isFile && System.currentTimeMillis() - at < FRESH_MS) {
            BackupBlob(prefs.getString(KEY_NAME, null) ?: file.name, file.readBytes(), at)
        } else {
            null
        }
    }

    private fun fresh(context: Context): BackupBlob? {
        val file = File(File(context.cacheDir, DIR), PREPARED)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val bytes = runBlocking { Backups.bytes(context) } ?: return null
        val now = System.currentTimeMillis()
        val name = BackupFiles.name(LocalDate.now())
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
        prefs.edit {
            putString(KEY_NAME, name)
            putLong(KEY_AT, now)
        }
        return BackupBlob(name, bytes, now)
    }

    /** Une sauvegarde rendue par le téléphone : gardée, puis signalée. Renvoie le motif d'un échec. */
    private fun store(context: Context, name: String, bytes: ByteArray): String? = runCatching {
        val safe = name.takeIf { SAFE.matches(it) && BackupFiles.isBackup(it) } ?: BackupFiles.name(LocalDate.now())
        val file = File(File(context.filesDir, DIR), safe)
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
        // Les trois dernières rendues suffisent
        val dir = file.parentFile
        BackupFiles.outdated(dir?.list().orEmpty().toList(), KEEP).forEach { File(dir, it).delete() }
        DiagnosticLog.info(Area.TELEPHONE, "Téléphone : sauvegarde reçue, à restaurer depuis Sauvegarde")
        notify(context, file)
    }.fold({ null }, {
        DiagnosticLog.error(Area.TELEPHONE, "Téléphone : sauvegarde reçue non gardée", it)
        BackupTransfer.FAILED
    })

    private fun notify(context: Context, file: File) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL,
                context.getString(R.string.phones_title),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val open = Intent(context, BackupActivity::class.java)
            .putExtra(BackupActivity.EXTRA_FILE, file.absolutePath)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pending = PendingIntent.getActivity(
            context,
            NOTIFICATION,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_vera)
            .setContentTitle(context.getString(R.string.phone_backup_title))
            .setContentText(context.getString(R.string.phone_backup_text, file.name))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION, notification)
    }
}
