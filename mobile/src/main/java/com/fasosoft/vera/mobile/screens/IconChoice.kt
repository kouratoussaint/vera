package com.fasosoft.vera.mobile.screens

import androidx.annotation.DrawableRes
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.car.CarModels
import com.fasosoft.vera.mobile.scanner.PidGroup

/**
 * Dev Vera Mobile, Vera Mobile 0.12 (planches MobileVoitureAccueil et MobileIconesPlus) : quelle
 * icône pour une échéance, une valeur du boîtier ou une famille de « Toutes les valeurs ».
 */
internal object IconChoice {
    /** Mots du nom d'une échéance → icône ; sinon papier ou entretien. */
    private val DEADLINES = listOf(
        R.drawable.ic_vm_oil to "vidange huile",
        R.drawable.ic_vm_car_battery to "batterie",
        R.drawable.ic_vm_coolant to "refroidissement liquide",
        R.drawable.ic_vm_air to "air clim climatisation",
        R.drawable.ic_vm_counters to "visite technique controle",
        R.drawable.ic_vm_file_pdf to "assurance carte grise vignette",
    )

    /** PID (hexadécimal) → icône, pour les tuiles et les lignes du boîtier. */
    private val PIDS = mapOf(
        R.drawable.ic_vm_gauge_speed to "0D",
        R.drawable.ic_vm_gauge_rpm to "0C",
        R.drawable.ic_vm_coolant to "05",
        R.drawable.ic_vm_drop to "5E 10",
        R.drawable.ic_vm_tank to "2F",
        R.drawable.ic_vm_engine_block to "04 43",
        R.drawable.ic_vm_air to "0F 46 70",
        R.drawable.ic_vm_injector to "06 07 08 09",
        R.drawable.ic_vm_oil to "5C",
        R.drawable.ic_vm_catalyst to "3C 3D 3E 3F",
        R.drawable.ic_vm_pressure to "33 0B",
        R.drawable.ic_vm_throttle to "11 45 47 49 4C",
        R.drawable.ic_vm_spark to "0E",
        R.drawable.ic_vm_car_battery to "42",
    ).flatMap { (icon, codes) -> codes.split(' ').map { it.toInt(HEX) to icon } }.toMap()

    @DrawableRes
    fun deadline(name: String, paper: Boolean): Int {
        val words = CarModels.normalize(name).split(' ').toSet()
        return DEADLINES.firstOrNull { (_, keys) -> keys.split(' ').any { it in words } }?.first
            ?: if (paper) R.drawable.ic_vm_papers else R.drawable.ic_vm_maintenance
    }

    @DrawableRes
    fun pid(code: Int): Int? = PIDS[code]

    @DrawableRes
    fun group(group: PidGroup): Int = when (group) {
        PidGroup.MOTEUR -> R.drawable.ic_vm_engine_block
        PidGroup.AIR -> R.drawable.ic_vm_air
        PidGroup.CARBURANT -> R.drawable.ic_vm_tank
        PidGroup.DEPOLLUTION -> R.drawable.ic_vm_leaf
        PidGroup.COMPTEURS -> R.drawable.ic_vm_counters
    }

    private const val HEX = 16
}
