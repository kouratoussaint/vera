package com.fasosoft.vera.ui

import com.fasosoft.vera.feature.followup.Miles
import java.util.Locale

/** Nombres à la française des maquettes : « 1 240 », « 14,1 ». */
object Formats {
    private const val NBSP = ' '
    private const val GROUP = 3

    /** Entier groupé par milliers avec une espace insécable : « 148 320 ». */
    fun grouped(value: Int): String {
        val digits = kotlin.math.abs(
            value,
        ).toString().reversed().chunked(GROUP).joinToString(NBSP.toString()).reversed()
        return if (value < 0) "-$digits" else digits
    }

    fun km(value: Int): String = "${grouped(value)}${NBSP}km"

    /** v0.45 : « 92 162 mi », les miles d'un kilométrage. */
    fun miles(km: Int): String = "${grouped(Miles.fromKm(km))}${NBSP}mi"

    /** Décimal à une ou deux décimales, virgule française : « 14,1 », « 6,9 ». */
    fun decimal(value: Double, digits: Int = 1): String = String.format(Locale.FRENCH, "%.${digits}f", value)
}
