package com.fasosoft.vera.ui

import android.animation.AnimatorInflater
import android.animation.ValueAnimator
import android.view.View
import android.view.ViewGroup
import com.fasosoft.vera.R
import com.fasosoft.vera.service.VeraState

/**
 * Animations de Vera (v0.16) : courtes (150 à 300 ms), liées à une action ou à un changement
 * d'état, faites d'opacité, de déplacements et d'agrandissements seulement. Rien de décoratif
 * au-dessus de [MAX_KMH] ; rien du tout si les animations d'Android sont désactivées.
 */
object Motion {
    const val MAX_KMH = 10
    const val FADE_MS = 200L
    private const val ALERT_FADE_MS = 150L
    private const val ALERT_BEAT_MS = 125L
    private const val ALERT_SCALE = 1.04f

    /** Animations d'Android permises (réglage « animations désactivées » respecté). */
    fun enabled(): Boolean = ValueAnimator.areAnimatorsEnabled()

    /** Animation décorative permise : à l'arrêt ou presque, et animations d'Android permises. */
    fun allowed(): Boolean = enabled() && (VeraState.speed.value.speedKmh ?: 0) <= MAX_KMH

    /** Léger enfoncement à l'appui (96 %, 120 ms) : retour visuel au toucher. */
    fun pressable(view: View) {
        if (view.stateListAnimator == null) {
            view.stateListAnimator = AnimatorInflater.loadStateListAnimator(view.context, R.animator.vera_press)
        }
    }

    /** [pressable] pour chaque vue touchable de [root]. */
    fun pressableTree(root: View) {
        if (root.isClickable) pressable(root)
        if (root is ViewGroup) for (i in 0 until root.childCount) pressableTree(root.getChildAt(i))
    }

    /**
     * Affiche ou cache [view] en fondu ([FADE_MS]) : entrée et sortie du mode conduite. Fondu permis
     * à toute vitesse (une seule fois, au changement d'état), sauf animations d'Android coupées.
     */
    fun fade(view: View, visible: Boolean) {
        val shown = view.visibility == View.VISIBLE
        if (shown == visible) return
        view.animate().cancel()
        if (!enabled()) {
            view.alpha = 1f
            view.visibility = if (visible) View.VISIBLE else View.GONE
            return
        }
        if (visible) {
            view.alpha = 0f
            view.visibility = View.VISIBLE
            view.animate().alpha(1f).setDuration(FADE_MS).start()
        } else {
            view.animate().alpha(0f).setDuration(FADE_MS).withEndAction {
                view.visibility = View.GONE
                view.alpha = 1f
            }.start()
        }
    }

    /** Alerte de vitesse : fondu puis deux pulsations (400 ms), puis immobile. Seule animation en roulant. */
    fun alert(view: View, visible: Boolean) {
        val shown = view.visibility == View.VISIBLE
        if (shown == visible) return
        view.animate().cancel()
        view.visibility = if (visible) View.VISIBLE else View.GONE
        if (!visible || !enabled()) return
        view.alpha = 0f
        view.animate().alpha(1f).setDuration(ALERT_FADE_MS).withEndAction { beat(view, 2) }.start()
    }

    private fun beat(view: View, remaining: Int) {
        if (remaining == 0) return
        view.animate().scaleX(ALERT_SCALE).scaleY(ALERT_SCALE).setDuration(ALERT_BEAT_MS / 2).withEndAction {
            view.animate().scaleX(1f).scaleY(1f).setDuration(ALERT_BEAT_MS / 2).withEndAction {
                beat(view, remaining - 1)
            }.start()
        }.start()
    }

    /** Fondu enchaîné (changement de morceau) : le contenu change à mi-chemin. */
    fun crossfade(view: View, change: () -> Unit) {
        if (!allowed() || view.visibility != View.VISIBLE) {
            change()
            return
        }
        view.animate().cancel()
        view.animate().alpha(0f).setDuration(FADE_MS / 2).withEndAction {
            change()
            view.animate().alpha(1f).setDuration(FADE_MS / 2).start()
        }.start()
    }
}
