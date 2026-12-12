package com.fasosoft.vera.mobile.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.fasosoft.vera.mobile.R

/** Les cinq onglets de la barre du bas, dans l'ordre des maquettes. */
enum class Tab(@StringRes val label: Int, @DrawableRes val icon: Int) {
    HOME(R.string.tab_home, R.drawable.ic_vm_home),
    FOLLOWUP(R.string.tab_followup, R.drawable.ic_vm_followup),
    FUEL(R.string.tab_fuel, R.drawable.ic_vm_fuel),
    TRIPS(R.string.tab_trips, R.drawable.ic_vm_trips),
    SETTINGS(R.string.tab_settings, R.drawable.ic_vm_settings),
}
