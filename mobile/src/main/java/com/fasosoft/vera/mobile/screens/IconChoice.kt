package com.fasosoft.vera.mobile.screens

import androidx.annotation.DrawableRes
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.car.CarModels
import com.fasosoft.vera.mobile.scanner.PidGroup

/**
 * Dev Vera Mobile, Vera Mobile 0.12 (planches MobileVoitureAccueil et MobileIconesPlus) : quelle
 * icône pour une échéance, une valeur du boîtier ou une famille de « Toutes les valeurs » ; 0.13 :
 * entretiens, papiers et contrôles du Suivi.
 */
internal object IconChoice {
    /** Mots du nom d'un entretien ou d'un contrôle → icône, dans l'ordre (« liquide de frein » : frein). */
    private val THINGS = listOf(
        R.drawable.ic_vm_oil to "vidange huile",
        R.drawable.ic_vm_brake to "frein freins plaquettes disques",
        R.drawable.ic_vm_belt to "courroie courroies distribution",
        R.drawable.ic_vm_tyre to "pneu pneus permutation parallelisme geometrie roues",
        R.drawable.ic_vm_car_battery to "batterie",
        R.drawable.ic_vm_coolant to "refroidissement radiateur",
        R.drawable.ic_vm_spark to "bougie bougies allumage",
        R.drawable.ic_vm_fan to "clim climatisation habitacle pollen",
        R.drawable.ic_vm_tank to "carburant gazole essence gasoil",
        R.drawable.ic_vm_wiper to "laveglace essuieglace lave essuie balais",
        R.drawable.ic_vm_light to "feux phares clignotants ampoules eclairage",
        R.drawable.ic_vm_air to "air",
        R.drawable.ic_vm_coolant to "liquide",
    )

    /** Mots du nom d'un papier → icône (0.13). */
    private val PAPERS = listOf(
        R.drawable.ic_vm_shield to "assurance",
        R.drawable.ic_vm_inspection to "visite controle technique",
        R.drawable.ic_vm_license to "permis",
        R.drawable.ic_vm_coins to "vignette taxe patente",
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

    /** Échéance de l'accueil : papier ou entretien. */
    @DrawableRes
    fun deadline(name: String, paper: Boolean): Int = if (paper) paper(name) else task(name)

    /** Entretien ou contrôle de la semaine ; sinon la clé. */
    @DrawableRes
    fun task(name: String): Int = find(THINGS, name) ?: R.drawable.ic_vm_maintenance

    /** Papier ; sinon la feuille. */
    @DrawableRes
    fun paper(name: String): Int = find(PAPERS, name) ?: R.drawable.ic_vm_papers

    private fun find(table: List<Pair<Int, String>>, name: String): Int? {
        val words = CarModels.normalize(name).split(' ').toSet()
        return table.firstOrNull { (_, keys) -> keys.split(' ').any { it in words } }?.first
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
