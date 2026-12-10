package com.fasosoft.vera.support

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import androidx.activity.result.ActivityResultLauncher
import androidx.core.content.ContextCompat
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.UpdateRules
import java.io.File

/**
 * Ouvre le sélecteur de fichiers d'Android. Certains autoradios n'en ont pas : au lieu de planter,
 * renvoie faux pour que l'écran propose autre chose (v0.23).
 */
fun ActivityResultLauncher<Array<String>>.tryLaunch(types: Array<String>): Boolean = try {
    launch(types)
    true
} catch (missing: ActivityNotFoundException) {
    DiagnosticLog.warn(Area.APP, "Pas de sélecteur de fichiers sur cet appareil : ${missing.message}")
    false
}

/** Même chose pour enregistrer un fichier nommé [name] (v0.30) : faux sans sélecteur. */
@JvmName("tryLaunchCreate")
fun ActivityResultLauncher<String>.tryLaunch(name: String): Boolean = try {
    launch(name)
    true
} catch (missing: ActivityNotFoundException) {
    DiagnosticLog.warn(Area.APP, "Pas de sélecteur de fichiers pour enregistrer : ${missing.message}")
    false
}

/**
 * Fichiers `vera…apk` posés à la racine des clés et cartes branchées, ou dans Téléchargements,
 * le plus récent d'abord. Demande la lecture du stockage (jusqu'à Android 9).
 */
fun apksOnStorage(context: Context): List<File> {
    val roots = Backups.removableDirs(context).mapNotNull { UpdateRules.volumeRoot(it.path) }.map(::File) +
        Environment.getExternalStorageDirectory() +
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS) +
        BluetoothInbox.folders(context)
    return roots.distinct().flatMap { root ->
        UpdateRules.candidates(root.list()?.toList().orEmpty()).map { File(root, it) }
    }.sortedByDescending { it.name.lowercase() }
}

/** Lecture du stockage partagé : possible jusqu'à Android 9, avec l'autorisation. */
fun canReadStorage(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
    PackageManager.PERMISSION_GRANTED
