package com.fasosoft.vera.mobile.scanner

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.ScannerActivity

/**
 * Garde la lecture du boîtier (et l'enregistrement) quand l'écran s'éteint ou qu'on change d'appli
 * (Vera Mobile 0.9) : service au premier plan de type « appareil connecté », avec une notification
 * discrète qui rouvre l'écran du boîtier. Il ne fait rien d'autre : tout est dans [Scanner].
 */
class ScannerService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        channel()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        } else {
            0
        }
        val shown = runCatching { ServiceCompat.startForeground(this, ID, notification(), type) }
        if (shown.isFailure) stopSelf()
        return START_NOT_STICKY
    }

    private fun notification() = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_vm_engine)
        .setContentTitle(getString(R.string.scanner_notification_title))
        .setContentText(getString(R.string.scanner_notification_text))
        .setColor(ContextCompat.getColor(this, R.color.vm_accent))
        .setOngoing(true)
        .setSilent(true)
        .setContentIntent(
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, ScannerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
        )
        .build()

    private fun channel() {
        val channel = NotificationChannel(
            CHANNEL,
            getString(R.string.scanner_channel),
            NotificationManager.IMPORTANCE_LOW,
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL = "boitier_obd"
        private const val ID = 4_201

        fun start(context: Context) {
            runCatching { ContextCompat.startForegroundService(context, Intent(context, ScannerService::class.java)) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ScannerService::class.java))
        }
    }
}
