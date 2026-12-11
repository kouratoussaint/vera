package com.fasosoft.vera.feature.followup

import kotlin.math.roundToInt

/** v0.45 : le kilométrage du compteur, aussi en miles (1 mile = 1,609344 km). */
object Miles {
    const val KM_PER_MILE = 1.609344

    /** Miles arrondis au mile près. */
    fun fromKm(km: Int): Int = (km / KM_PER_MILE).roundToInt()
}
