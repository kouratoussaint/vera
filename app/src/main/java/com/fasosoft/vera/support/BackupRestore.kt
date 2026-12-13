package com.fasosoft.vera.support

import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Process
import android.os.SystemClock
import com.fasosoft.vera.MainActivity
import com.fasosoft.vera.core.support.BackupFiles
import com.fasosoft.vera.core.support.BackupFormat
import java.io.File

/**
 * Restauration d'une sauvegarde (F30), par exemple sur un second autoradio. Les fichiers relus
 * sont d'abord posés à part ; ils ne remplacent les données qu'au redémarrage de Vera, avant
 * l'ouverture de la moindre base ou du moindre réglage.
 */
object BackupRestore {
    private const val PENDING = "restauration"
    private const val READY = "prete"
    private const val RESTART_DELAY_MS = 1_000L

    /**
     * Sauvegardes trouvées dans le dossier de Vera sur les clés et cartes branchées, et reçues par
     * Bluetooth (v0.30), la plus récente d'abord.
     */
    fun found(context: Context): List<File> = (Backups.removableDirs(context) + BluetoothInbox.folders(context))
        .flatMap { dir -> dir.listFiles().orEmpty().filter { BackupFiles.isBackup(it.name) } }
        .distinctBy { it.path }
        .sortedByDescending { it.name }

    /** Pose les fichiers relus, déjà vérifiés par [BackupFormat.decrypt], en attendant le redémarrage. */
    fun stage(context: Context, files: Map<String, ByteArray>) {
        val dir = File(context.filesDir, PENDING)
        dir.deleteRecursively()
        // v0.75 : la copie pour le téléphone (`vera-mobile/copie.json`) n'est jamais restaurée
        files.filterKeys { it != BackupFormat.PHONE_COPY }.forEach { (name, content) ->
            check(BackupFormat.restorable(name)) { "Nom refusé : $name" }
            File(dir, name).apply { parentFile?.mkdirs() }.writeBytes(content)
        }
        File(dir, READY).writeText("1")
    }

    /**
     * Au démarrage de l'appli : remplace toutes les données de Vera par celles de la sauvegarde.
     * Renvoie vrai si une restauration a eu lieu.
     */
    fun applyPending(context: Context): Boolean {
        val dir = File(context.filesDir, PENDING)
        if (!File(dir, READY).exists()) {
            dir.deleteRecursively()
            return false
        }
        val databases = File(context.applicationInfo.dataDir, "databases")
        val prefs = File(context.applicationInfo.dataDir, "shared_prefs")
        // Aucun reste de l'ancien garage : un véhicule absent de la sauvegarde ne doit pas resurgir
        databases.listFiles().orEmpty().filter { it.name.startsWith("vera-suivi") }.forEach { it.delete() }
        Backups.files(context).filter { it.first.startsWith("shared_prefs/") }.forEach { it.second.delete() }
        databases.mkdirs()
        File(dir, "databases").listFiles().orEmpty().forEach { it.copyTo(File(databases, it.name), overwrite = true) }
        File(dir, "shared_prefs").listFiles().orEmpty().forEach { it.copyTo(File(prefs, it.name), overwrite = true) }
        dir.deleteRecursively()
        return true
    }

    /** Relance Vera pour appliquer la restauration (Android peut demander de la rouvrir à la main). */
    fun restart(activity: Activity) {
        val intent = Intent(activity, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        val pending = PendingIntent.getActivity(
            activity,
            0,
            intent,
            PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        activity.getSystemService(AlarmManager::class.java)
            ?.set(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + RESTART_DELAY_MS, pending)
        activity.finishAffinity()
        Process.killProcess(Process.myPid())
    }
}
