package com.fasosoft.vera.mobile.motion

import android.content.Context
import android.provider.Settings
import android.view.animation.PathInterpolator
import com.fasosoft.vera.mobile.AppPrefs

/**
 * Mouvement de Vera Mobile (cadrage, « Mouvement ») : une seule courbe, quelques durées. Tout
 * devient instantané si l'utilisateur coupe les animations dans l'appli, ou si Android les a
 * supprimées (accessibilité, options pour les développeurs).
 */
internal object Motion {
    /** `cubic-bezier(.2,.8,.2,1)` des maquettes. */
    val curve get() = PathInterpolator(CURVE_X1, CURVE_Y1, CURVE_X2, 1f)

    private const val CURVE_X1 = 0.2f
    private const val CURVE_Y1 = 0.8f
    private const val CURVE_X2 = 0.2f

    const val TAP_MS = 120L
    const val SMALL_MS = 200L
    const val PILL_MS = 320L
    const val SCREEN_MS = 340L
    const val SHEET_MS = 420L
    const val GAUGE_MS = 1000L
    const val COUNT_MS = 1100L
    const val DRIVE_MS = 900L

    /** Écart entre deux cartes qui arrivent en cascade, et retard de la première. */
    const val CASCADE_STEP_MS = 60L
    const val CASCADE_FIRST_MS = 80L

    /** Glissement d'un écran, et montée d'une carte, en dp. */
    const val SCREEN_SHIFT_DP = 40f
    const val RISE_DP = 14f

    fun enabled(context: Context): Boolean {
        val scale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        return AppPrefs(context).motion && scale > 0f
    }

    /** Une durée, ou zéro si le mouvement est coupé. */
    fun ms(context: Context, duration: Long): Long = if (enabled(context)) duration else 0L
}
