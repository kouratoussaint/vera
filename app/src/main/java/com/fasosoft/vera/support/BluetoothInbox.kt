package com.fasosoft.vera.support

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Environment
import androidx.core.app.NotificationCompat
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.BackupFiles
import com.fasosoft.vera.core.support.UpdateRules
import java.io.File

/**
 * Fichiers reçus par Bluetooth (v0.30) : une mise à jour `vera…apk` ou une sauvegarde envoyée
 * depuis le téléphone est signalée par une notification, sans clé USB. Android range ces fichiers
 * dans un dossier « bluetooth » (selon les autoradios, à la racine ou dans Téléchargements).
 * Lecture du stockage nécessaire (jusqu'à Android 9).
 */
object BluetoothInbox {
    private const val PREFS = "vera-boite-bluetooth"
    private const val KEY_SEEN = "vu"
    private const val CHANNEL = "bluetooth"
    private const val BACKUP_NOTIFICATION = 34

    /** Dossiers où l'appli Bluetooth d'Android range ce qu'elle reçoit. */
    fun folders(context: Context): List<File> {
        if (!canReadStorage(context)) return emptyList()
        val root = Environment.getExternalStorageDirectory()
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        return listOf(
            File(root, "bluetooth"),
            File(root, "Bluetooth"),
            File(downloads, "bluetooth"),
            File(downloads, "Bluetooth"),
        )
            .filter { it.isDirectory }
    }

    /** À appeler régulièrement : signale une seule fois chaque fichier nouveau. */
    fun check(context: Context) {
        val files = folders(context).flatMap { it.listFiles().orEmpty().toList() }
        val apk = files.filter { it.name in UpdateRules.candidates(listOf(it.name)) }.maxByOrNull { it.lastModified() }
        val backup = files.filter { BackupFiles.isBackup(it.name) }.maxByOrNull { it.lastModified() }
        apk?.takeIf { firstTime(context, it) }?.let {
            DiagnosticLog.info(Area.MAJ, "APK reçu par Bluetooth : ${it.name}")
            notifyUpdate(context, it, R.string.inbox_update_title)
        }
        backup?.takeIf { firstTime(context, it) }?.let {
            DiagnosticLog.info(Area.APP, "Sauvegarde reçue par Bluetooth : ${it.name}")
            notifyBackup(context, it)
        }
    }

    private fun firstTime(context: Context, file: File): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val id = "${file.name}:${file.lastModified()}"
        val seen = prefs.getStringSet(KEY_SEEN, emptySet()).orEmpty()
        if (id in seen) return false
        prefs.edit().putStringSet(KEY_SEEN, seen + id).apply()
        return true
    }

    private fun notifyBackup(context: Context, file: File) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL,
                context.getString(R.string.inbox_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val open = Intent(context, BackupActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pending = PendingIntent.getActivity(
            context,
            0,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_vera)
            .setContentTitle(context.getString(R.string.inbox_backup_title))
            .setContentText(context.getString(R.string.inbox_backup_text, file.name))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        manager.notify(BACKUP_NOTIFICATION, notification)
    }
}
