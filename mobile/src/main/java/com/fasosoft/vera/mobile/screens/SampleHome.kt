package com.fasosoft.vera.mobile.screens

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.fasosoft.vera.mobile.R

/** Une échéance de l'accueil ; [soon] la colore en ambre. */
internal class Deadline(
    @DrawableRes val icon: Int,
    @StringRes val name: Int,
    @StringRes val value: Int,
    val soon: Boolean,
)

/**
 * Données d'exemple de l'accueil, celles des maquettes (Corolla 2014, 148 320 km…). Elles
 * laisseront la place à la copie des données de Vera au lot M1 (`snapshot`).
 */
internal object SampleHome {
    const val ODOMETER_KM = 148_320L
    const val HEALTH = 92
    const val EVENING_HOUR = 18

    val deadlines = listOf(
        Deadline(R.drawable.ic_vm_papers, R.string.home_insurance, R.string.home_insurance_value, soon = true),
        Deadline(R.drawable.ic_vm_maintenance, R.string.home_oil, R.string.home_oil_value, soon = true),
        Deadline(R.drawable.ic_vm_papers, R.string.home_inspection, R.string.home_inspection_value, soon = false),
    )
}
