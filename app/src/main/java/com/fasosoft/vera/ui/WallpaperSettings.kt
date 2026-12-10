package com.fasosoft.vera.ui

import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import com.fasosoft.vera.R
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.ActivityThemeSettingsBinding
import com.fasosoft.vera.support.tryLaunch

/** Apparence (v0.31) : fond d'écran aucun, image du thème, ou ta photo. */
internal fun showWallpaper(
    activity: VeraActivity,
    binding: ActivityThemeSettingsBinding,
    preferences: VeraPreferences,
    picker: ActivityResultLauncher<Array<String>>,
) {
    val buttons = mapOf(
        WallpaperMode.OFF to binding.wallpaperOff,
        WallpaperMode.THEME to binding.wallpaperTheme,
        WallpaperMode.PHOTO to binding.wallpaperPhoto,
    )
    buttons.forEach { (mode, button) ->
        button.isActivated = mode == preferences.wallpaper
        button.setOnClickListener {
            if (mode == WallpaperMode.PHOTO) {
                // Sans sélecteur de fichiers : vera-fond.jpg sur la clé, dans Téléchargements ou reçue par Bluetooth
                if (!picker.tryLaunch(
                        arrayOf("image/*"),
                    )
                ) {
                    photoChosen(activity, preferences, WallpaperPhoto.importFromStorage(activity))
                }
            } else {
                preferences.wallpaper = mode
                VoiceScreens.refreshAll()
            }
        }
    }
}

/** Photo importée (ou pas) : le fond passe sur la photo et les écrans se redessinent. */
internal fun photoChosen(activity: VeraActivity, preferences: VeraPreferences, imported: Boolean) {
    if (!imported) {
        Toast.makeText(activity, R.string.wallpaper_photo_missing, Toast.LENGTH_LONG).show()
        return
    }
    preferences.wallpaper = WallpaperMode.PHOTO
    Toast.makeText(activity, R.string.wallpaper_photo_done, Toast.LENGTH_SHORT).show()
    VoiceScreens.refreshAll()
}
