package com.fasosoft.vera.mobile.motion

import kotlin.math.pow
import kotlin.math.roundToLong

/** Calculs du mouvement, sans Android (testés sur la JVM). */
object Easing {
    private const val CUBIC = 3.0

    /** Sortie cubique du compteur de l'accueil : rapide d'abord, puis il se pose. */
    fun outCubic(fraction: Float): Float = (1 - (1 - fraction.coerceIn(0f, 1f).toDouble()).pow(CUBIC)).toFloat()

    /** Valeur affichée par le compteur à [fraction] de son défilement. */
    fun countUp(target: Long, fraction: Float): Long = (target * outCubic(fraction).toDouble()).roundToLong()

    /** Retard de la carte n° [index] d'une cascade (60 ms d'écart, la première à 80 ms). */
    fun cascadeDelay(index: Int): Long = Motion.CASCADE_FIRST_MS + index * Motion.CASCADE_STEP_MS

    /** Sens d'un changement d'onglet : +1 vers la droite (l'écran vient de droite), −1 sinon. */
    fun direction(from: Int, to: Int): Int = if (to >= from) 1 else -1
}
