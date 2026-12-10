package com.fasosoft.vera.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.UpdateRules
import com.fasosoft.vera.support.Backups
import com.fasosoft.vera.support.BluetoothInbox
import com.fasosoft.vera.support.DiagnosticLog
import java.io.File
import java.io.InputStream

/** Fond d'écran de l'accueil et du lanceur (v0.31). */
enum class WallpaperMode { OFF, THEME, PHOTO }

/**
 * Photo du conducteur en fond d'écran (v0.31). Sans sélecteur de fichiers (autoradio), Vera
 * cherche une image nommée `vera-fond.jpg` (ou `.png`) à la racine de la clé USB, dans son dossier
 * sur la clé, dans Téléchargements ou parmi les fichiers reçus par Bluetooth. L'image est
 * réduite à la taille de l'écran et gardée dans l'appli ; l'original n'est pas modifié.
 */
object WallpaperPhoto {
    private val NAMES = setOf("vera-fond.jpg", "vera-fond.jpeg", "vera-fond.png")
    private const val MAX_WIDTH = 1280
    private const val MAX_HEIGHT = 800
    private const val QUALITY = 88

    fun file(context: Context) = File(context.filesDir, "fond-perso.jpg")

    /** Cherche `vera-fond.jpg` sur les clés, dans Téléchargements et parmi les fichiers Bluetooth ; vrai si trouvée. */
    fun importFromStorage(context: Context): Boolean {
        val roots =
            Backups.removableDirs(context).flatMap { dir ->
                listOfNotNull(dir, UpdateRules.volumeRoot(dir.path)?.let(::File))
            } +
                listOf(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)).filter {
                    canReadStorage(context)
                } +
                BluetoothInbox.folders(context)
        val found = roots.asSequence().flatMap { it.listFiles().orEmpty().asSequence() }
            .firstOrNull { it.name.lowercase() in NAMES } ?: return false
        DiagnosticLog.info(Area.APP, "Photo de fond trouvée : ${found.path}")
        return found.inputStream().use { save(context, it) }
    }

    /** Photo choisie avec le sélecteur de fichiers, quand l'appareil en a un. */
    fun importFromUri(context: Context, uri: Uri): Boolean =
        context.contentResolver.openInputStream(uri)?.use { save(context, it) } ?: false

    private fun save(context: Context, input: InputStream): Boolean {
        val bytes = input.readBytes()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= MAX_WIDTH && bounds.outHeight / (sample * 2) >= MAX_HEIGHT) sample *= 2
        val image =
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: return false
        file(context).outputStream().use { image.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
        return true
    }
}

private fun canReadStorage(context: Context) = com.fasosoft.vera.support.canReadStorage(context)
