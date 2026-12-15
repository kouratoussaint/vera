package com.fasosoft.vera.core.support

/**
 * v0.79 (demande du porteur, 15 déc.) : Vera parle 5 crans au-dessus du volume de lecture en cours
 * (échelle de l'autoradio, 0 à [MAX]), puis le volume revient comme avant. Si le conducteur (ou une
 * commande « monte le son ») change le volume pendant qu'elle parle, Vera ne le remet pas. Sans Android.
 */
class VoiceBoost(private val step: Int = STEP) {
    private var before: Int? = null
    private var raised: Int? = null

    /** Vera commence à parler : le volume à demander, ou null (rien à faire). */
    fun begin(current: Int?, muted: Boolean): Int? {
        val target = current?.let { (it + step).coerceAtMost(MAX) }
        val ok = raised == null && !muted && target != null && target != current
        if (ok) {
            before = current
            raised = target
        }
        return target.takeIf { ok }
    }

    /** Vera a fini : le volume à remettre, ou null si quelqu'un l'a changé entre-temps. */
    fun end(current: Int?): Int? {
        val restore = before.takeIf { raised != null && current == raised }
        before = null
        raised = null
        return restore
    }

    /** Vrai tant que le volume est monté pour la voix. */
    val active: Boolean get() = raised != null

    companion object {
        const val STEP = 5
        const val MAX = 40
    }
}
