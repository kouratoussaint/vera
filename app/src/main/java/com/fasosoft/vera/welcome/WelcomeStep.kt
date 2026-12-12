package com.fasosoft.vera.welcome

import androidx.annotation.AttrRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.fasosoft.vera.R

/** Les étapes du démarrage guidé (v0.45), dans l'ordre ; v0.56 : restaurer une sauvegarde d'abord. */
internal enum class WelcomeStep(@DrawableRes val icon: Int, @StringRes val heading: Int, @StringRes val text: Int) {
    RESTORE(R.drawable.ic_m_restore, R.string.welcome_restore, R.string.welcome_restore_text),
    LAUNCHER(R.drawable.ic_m_home, R.string.welcome_launcher, R.string.welcome_launcher_text),
    PERMISSIONS(R.drawable.ic_m_shield, R.string.welcome_permissions, R.string.welcome_permissions_text),
    MICROPHONE(R.drawable.ic_m_mic, R.string.welcome_mic, R.string.welcome_mic_text),
    OBD(R.drawable.ic_m_obd, R.string.welcome_obd, R.string.welcome_obd_text),
    VEHICLE(R.drawable.ic_m_car, R.string.welcome_vehicle, R.string.welcome_vehicle_text),
}

/** Où en est une étape : texte et couleur d'état, action principale et action secondaire. */
internal class StepState(
    val state: String,
    @AttrRes val color: Int,
    @StringRes val action: Int? = null,
    val onAction: () -> Unit = {},
    @StringRes val second: Int? = null,
    val onSecond: () -> Unit = {},
)
