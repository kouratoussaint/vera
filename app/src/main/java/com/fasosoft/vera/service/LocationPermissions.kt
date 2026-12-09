package com.fasosoft.vera.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/** Raccourcis pour les autorisations de localisation utilisées par l'alerte de vitesse. */
object LocationPermissions {
    /** À demander ensemble (Android 12 et plus refuse la précise seule). */
    val FOREGROUND = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    fun hasPrecise(context: Context): Boolean = granted(context, Manifest.permission.ACCESS_FINE_LOCATION)

    /**
     * « Toujours autoriser » : nécessaire sur Android 10 et plus pour que l'alerte marche quand Vera
     * démarre toute seule, sans qu'on ouvre l'appli. Inutile avant Android 10.
     */
    fun hasBackground(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
        granted(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION)

    private fun granted(context: Context, permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
