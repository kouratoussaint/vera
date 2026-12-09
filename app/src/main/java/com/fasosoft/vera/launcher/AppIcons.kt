package com.fasosoft.vera.launcher

import androidx.annotation.DrawableRes
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.launcher.AppEntry
import com.fasosoft.vera.feature.launcher.normalize

/**
 * Icône de la maquette pour les applis courantes de l'autoradio (radio, caméra de recul,
 * égaliseur…) ; null pour une autre appli, qui garde alors sa propre icône.
 */
object AppIcons {
    @DrawableRes
    fun of(app: AppEntry, own: String): Int? {
        if (app.packageName == own) return R.drawable.ic_m_mic
        val words = normalize("${app.label} ${app.packageName}")
        return ICONS.firstOrNull { (keys, _) -> keys.any { it in words } }?.second
    }

    private val ICONS = listOf(
        listOf("bluetooth", "btphone") to R.drawable.ic_m_bluetooth,
        listOf("radio", "tuner") to R.drawable.ic_m_radio,
        listOf("musique", "music", "mp3") to R.drawable.ic_m_music,
        listOf("recopie", "mirror", "carplay", "zlink", "easyconnect", "carlink", "autolink") to R.drawable.ic_m_cast,
        listOf("navigation", "gps", "maps", "waze", "igo", "sygic", "osmand") to R.drawable.ic_m_navigation,
        listOf("telephone", "phone", "dialer", "appel") to R.drawable.ic_m_phone,
        listOf("video", "film", "movie") to R.drawable.ic_m_video,
        listOf("galerie", "gallery", "photo") to R.drawable.ic_m_image,
        listOf("egaliseur", "equalizer", "equaliseur") to R.drawable.ic_m_sliders,
        listOf("camera", "recul", "dvr") to R.drawable.ic_m_camera,
        listOf("fichiers", "files", "explorateur", "filemanager") to R.drawable.ic_m_folder,
        listOf("navigateur", "browser", "chrome", "firefox") to R.drawable.ic_m_globe,
        listOf("horloge", "clock", "alarme") to R.drawable.ic_m_clock,
        listOf("calculatrice", "calculator") to R.drawable.ic_m_calculator,
        listOf("volant", "steering") to R.drawable.ic_m_wheel,
        listOf("parametres", "settings", "reglages") to R.drawable.ic_m_gear,
    )
}
