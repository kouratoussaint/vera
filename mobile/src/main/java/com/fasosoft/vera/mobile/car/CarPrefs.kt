package com.fasosoft.vera.mobile.car

import android.content.Context
import androidx.core.content.edit
import java.io.File

/** Ce que l'accueil dessine : la silhouette, la couleur, et d'où vient la silhouette. */
internal data class CarLook(val shape: CarShape, val color: CarColor, val guess: CarGuess?, val chosen: Boolean) {
    companion object {
        /** Le choix à la main l'emporte, puis le modèle reconnu dans [name], puis la berline. */
        fun of(name: String?, chosen: CarShape?, color: CarColor): CarLook {
            val guess = CarModels.guess(name)
            return CarLook(chosen ?: guess?.shape ?: CarShape.BERLINE, color, guess, chosen != null)
        }
    }
}

/**
 * Dev Vera Mobile, Vera Mobile 0.12 : réglage « Ma voiture », propre au téléphone. Dessin automatique
 * (d'après le nom du véhicule de Vera) ou choisi à la main, couleur (blanc par défaut), et photo
 * gardée dans les fichiers de l'appli, jamais envoyée.
 */
internal class CarPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val files = context.applicationContext.filesDir

    /** Silhouette choisie à la main ; null : automatique. */
    var shape: CarShape?
        get() = CarShape.of(prefs.getString(SHAPE, null))
        set(value) = prefs.edit { putString(SHAPE, value?.name) }

    var color: CarColor
        get() = CarColor.of(prefs.getString(COLOR, null))
        set(value) = prefs.edit { putString(COLOR, value.name) }

    val photo: File get() = File(File(files, FOLDER), PHOTO)

    fun hasPhoto(): Boolean = photo.isFile

    /** Le dessin enregistré pour le véhicule [name]. */
    fun look(name: String?): CarLook = CarLook.of(name, shape, color)

    private companion object {
        const val FILE = "voiture"
        const val SHAPE = "silhouette"
        const val COLOR = "couleur"
        const val FOLDER = "voiture"
        const val PHOTO = "photo.jpg"
    }
}
