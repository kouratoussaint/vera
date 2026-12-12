package com.fasosoft.vera.mobile.ui

/** Mise en forme des nombres à la française, comme sur les maquettes (« 148 320 km »). */
object Formats {
    private const val KM_PER_MILE = 1.609344
    private const val GROUP = 3

    /** Milliers séparés par une espace insécable fine. */
    fun thousands(value: Long): String {
        val digits = kotlin.math.abs(value).toString()
        val grouped = digits.reversed().chunked(GROUP).joinToString(" ").reversed()
        return if (value < 0) "−$grouped" else grouped
    }

    fun miles(km: Long): Long = Math.round(km / KM_PER_MILE)
}
