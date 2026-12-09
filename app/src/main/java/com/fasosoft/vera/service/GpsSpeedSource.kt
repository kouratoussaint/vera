package com.fasosoft.vera.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat

/**
 * Reçoit les positions du GPS de l'appareil (sans internet), une par seconde.
 * Signale [Listener.onSignalLost] quand aucune position n'arrive pendant quelques secondes.
 */
class GpsSpeedSource(context: Context, private val listener: Listener) : LocationListener {
    interface Listener {
        /** [reportedMetersPerSecond] est `null` quand le GPS ne fournit pas de vitesse. */
        fun onFix(latitude: Double, longitude: Double, elapsedMillis: Long, reportedMetersPerSecond: Float?)

        fun onSignalLost(providerEnabled: Boolean)
    }

    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(LocationManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val watchdog = Runnable { listener.onSignalLost(isProviderEnabled()) }
    private var running = false

    /** Démarre l'écoute ; renvoie `false` sans autorisation de localisation précise. */
    fun start(): Boolean {
        val permitted = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (permitted && !running) {
            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, INTERVAL_MS, 0f, this, Looper.getMainLooper())
            running = true
            armWatchdog()
        }
        return permitted
    }

    fun stop() {
        if (!running) return
        manager.removeUpdates(this)
        handler.removeCallbacks(watchdog)
        running = false
    }

    fun isProviderEnabled(): Boolean = manager.isProviderEnabled(LocationManager.GPS_PROVIDER)

    override fun onLocationChanged(location: Location) {
        armWatchdog()
        val speed = if (location.hasSpeed()) location.speed else null
        listener.onFix(location.latitude, location.longitude, SystemClock.elapsedRealtime(), speed)
    }

    override fun onProviderDisabled(provider: String) {
        listener.onSignalLost(providerEnabled = false)
    }

    override fun onProviderEnabled(provider: String) = Unit

    @Deprecated("Appelée seulement avant Android 10")
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit

    private fun armWatchdog() {
        handler.removeCallbacks(watchdog)
        handler.postDelayed(watchdog, SIGNAL_TIMEOUT_MS)
    }

    private companion object {
        const val INTERVAL_MS = 1_000L
        const val SIGNAL_TIMEOUT_MS = 5_000L
    }
}
