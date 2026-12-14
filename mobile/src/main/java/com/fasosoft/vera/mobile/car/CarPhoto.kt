package com.fasosoft.vera.mobile.car

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File

/**
 * Dev Vera Mobile, Vera Mobile 0.12 : la photo de « Ma voiture ». Copiée réduite (1 600 px au plus,
 * redressée d'après l'appareil photo) dans les fichiers de l'appli ; elle n'en sort jamais.
 */
internal object CarPhoto {
    private const val MAX_SIDE = 1600
    private const val QUALITY = 85
    private const val QUARTER = 90f
    private const val HALF = 180f
    private const val THREE_QUARTERS = 270f

    /** Copie l'image choisie dans [target] ; false si elle ne se lit pas. */
    fun import(resolver: ContentResolver, uri: Uri, target: File): Boolean {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val sample = sample(maxOf(bounds.outWidth, bounds.outHeight), MAX_SIDE)
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }
        val turn = resolver.openInputStream(uri)?.use { rotation(ExifInterface(it)) } ?: 0f
        val bitmap = decoded?.let { fit(rotate(it, turn)) } ?: return false
        target.parentFile?.mkdirs()
        target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
        return true
    }

    /** La photo gardée, réduite pour une vue de [width] pixels. */
    fun load(file: File, width: Int): Bitmap? {
        if (!file.isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        val sample = sample(bounds.outWidth, width.coerceAtLeast(1))
        return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    /** Plus grande puissance de 2 qui garde au moins [target] pixels sur le côté [side]. */
    fun sample(side: Int, target: Int): Int {
        var sample = 1
        while (side / (sample * 2) >= target) sample *= 2
        return sample
    }

    private fun rotation(exif: ExifInterface): Float = when (
        exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    ) {
        ExifInterface.ORIENTATION_ROTATE_90 -> QUARTER
        ExifInterface.ORIENTATION_ROTATE_180 -> HALF
        ExifInterface.ORIENTATION_ROTATE_270 -> THREE_QUARTERS
        else -> 0f
    }

    private fun rotate(bitmap: Bitmap, degrees: Float): Bitmap = if (degrees == 0f) {
        bitmap
    } else {
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(degrees) }, true)
    }

    private fun fit(bitmap: Bitmap): Bitmap {
        val side = maxOf(bitmap.width, bitmap.height)
        if (side <= MAX_SIDE) return bitmap
        val scale = MAX_SIDE.toFloat() / side
        return Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
    }
}
