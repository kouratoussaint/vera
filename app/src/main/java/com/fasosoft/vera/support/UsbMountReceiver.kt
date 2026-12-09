package com.fasosoft.vera.support

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.UpdateRules
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Clé USB ou carte SD branchée :
 *
 * - F30 : la sauvegarde automatique du jour s'y écrit, si un mot de passe est choisi ;
 * - F33 : si un fichier `vera…apk` est à la racine, Vera le signale par une notification qui
 *   ouvre l'écran de mise à jour. Possible jusqu'à Android 10 seulement, avec l'autorisation de
 *   lire le stockage ; sinon on choisit le fichier depuis l'écran.
 */
class UsbMountReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MEDIA_MOUNTED) backup(context)
        lookForUpdate(context, intent)
    }

    private fun backup(context: Context) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            try {
                Backups.autoIfDue(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }

    private fun lookForUpdate(context: Context, intent: Intent) {
        val root = intent.data?.path?.takeIf {
            intent.action == Intent.ACTION_MEDIA_MOUNTED && canRead(context)
        }?.let(::File)
        val found = root?.let { UpdateRules.candidates(it.list()?.toList().orEmpty()).firstOrNull() } ?: return
        DiagnosticLog.info(Area.MAJ, "APK trouvé sur une clé : $found")
        notify(context, File(root, found))
    }

    private fun canRead(context: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
        PackageManager.PERMISSION_GRANTED

    private fun notify(context: Context, apk: File) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL,
                context.getString(R.string.update_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val open = Intent(context, UpdateActivity::class.java)
            .putExtra(UpdateActivity.EXTRA_FILE, apk.path)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pending = PendingIntent.getActivity(
            context,
            0,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_vera)
            .setContentTitle(context.getString(R.string.update_found_title))
            .setContentText(apk.name)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    private companion object {
        const val CHANNEL = "updates"
        const val NOTIFICATION_ID = 33
    }
}
