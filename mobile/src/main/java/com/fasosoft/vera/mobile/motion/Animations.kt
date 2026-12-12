package com.fasosoft.vera.mobile.motion

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.TextView
import com.fasosoft.vera.mobile.R

/**
 * Les mouvements des maquettes, en animations de vues : écran qui glisse, cartes en cascade,
 * jauges qui se remplissent, compteur qui défile, voiture qui entre puis flotte, attente.
 * Mouvement coupé : chaque vue prend tout de suite sa position finale, aucune boucle ne tourne.
 */
internal fun View.dp(value: Float) = value * resources.displayMetrics.density

/** Changement d'onglet : glisse de 40 dp depuis le côté de l'onglet choisi, avec un fondu. */
internal fun View.enterScreen(direction: Int) {
    if (!Motion.enabled(context)) return
    translationX = direction * dp(Motion.SCREEN_SHIFT_DP)
    alpha = 0f
    animate().translationX(0f).alpha(1f).setDuration(Motion.SCREEN_MS).setInterpolator(Motion.curve).start()
}

/** Carte n° [index] d'une cascade : monte de 14 dp, 60 ms après la précédente. */
internal fun View.rise(index: Int) {
    if (!Motion.enabled(context)) return
    alpha = 0f
    translationY = dp(Motion.RISE_DP)
    animate().alpha(1f).translationY(0f).setStartDelay(Easing.cascadeDelay(index))
        .setDuration(Motion.SHEET_MS).setInterpolator(Motion.curve).start()
}

/** Jauge qui se remplit depuis zéro, de gauche à droite. */
internal fun View.growX(delay: Long = GAUGE_DELAY_MS) {
    pivotX = 0f
    if (!Motion.enabled(context)) return
    scaleX = 0f
    animate().scaleX(1f).setStartDelay(delay).setDuration(GAUGE_FILL_MS).setInterpolator(Motion.curve).start()
}

/** Voiture de l'accueil : entre par la gauche, puis flotte de 4 dp. */
internal fun View.driveIn() {
    if (!Motion.enabled(context)) return
    translationX = -dp(DRIVE_SHIFT_DP)
    alpha = 0f
    animate().translationX(0f).alpha(1f).setDuration(Motion.DRIVE_MS).setInterpolator(Motion.curve)
        .withEndAction { loop(ObjectAnimator.ofFloat(this, View.TRANSLATION_Y, 0f, -dp(FLOAT_DP)), FLOAT_MS) }
        .start()
}

/** Pastille « synchronisé » qui respire. */
internal fun View.breathe() {
    if (!Motion.enabled(context)) return
    loop(ObjectAnimator.ofFloat(this, View.ALPHA, 1f, BREATH_ALPHA), BREATH_MS)
}

/** Icône qui tourne pendant une attente ; [stop] la remet droite. */
internal fun View.spin(stop: Boolean = false) {
    (getTag(R.id.vm_tag_spin) as? ObjectAnimator)?.cancel()
    rotation = 0f
    if (stop || !Motion.enabled(context)) return
    val spin = ObjectAnimator.ofFloat(this, View.ROTATION, 0f, FULL_TURN).apply {
        duration = SPIN_MS
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        start()
    }
    setTag(R.id.vm_tag_spin, spin)
}

/** Compteur qui défile de 0 à [target] (sortie cubique), mis en forme par [format]. */
internal fun TextView.countUp(target: Long, format: (Long) -> String) {
    if (!Motion.enabled(context)) {
        text = format(target)
        return
    }
    ValueAnimator.ofFloat(0f, 1f).apply {
        duration = Motion.COUNT_MS
        addUpdateListener { text = format(Easing.countUp(target, it.animatedFraction)) }
        start()
    }
}

/** Boucle aller-retour, arrêtée quand la vue quitte l'écran. */
private fun View.loop(animator: ObjectAnimator, halfMs: Long) {
    animator.duration = halfMs
    animator.repeatMode = ValueAnimator.REVERSE
    animator.repeatCount = ValueAnimator.INFINITE
    animator.interpolator = AccelerateDecelerateInterpolator()
    animator.start()
    addOnAttachStateChangeListener(
        object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = Unit

            override fun onViewDetachedFromWindow(view: View) = animator.cancel()
        },
    )
}

private const val GAUGE_DELAY_MS = 300L
private const val GAUGE_FILL_MS = 900L
private const val DRIVE_SHIFT_DP = 60f
private const val FLOAT_DP = 4f
private const val FLOAT_MS = 1800L
private const val BREATH_ALPHA = 0.35f
private const val BREATH_MS = 1200L
private const val SPIN_MS = 900L
private const val FULL_TURN = 360f
