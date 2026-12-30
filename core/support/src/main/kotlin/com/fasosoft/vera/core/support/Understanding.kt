package com.fasosoft.vera.core.support

import kotlin.math.roundToInt

/**
 * Mesure de la compréhension (v0.42) : combien de phrases Vera a comprises, sans jamais garder ce
 * qui a été dit. Sur option, les [KEPT] dernières phrases non comprises restent sur l'autoradio
 * ([recent]), pour voir quelles tournures ajouter ; elles ne sont pas sauvegardées. v1.1.1, à la
 * demande du porteur (30 déc.) : elles vont aussi dans le journal de diagnostic et le rapport d'essai.
 */
data class Understanding(val heard: Int = 0, val missed: Int = 0, val recent: List<String> = emptyList()) {
    /** Pourcentage de phrases comprises, ou null avant la première phrase. */
    val rate: Int? get() = if (heard == 0) null else ((heard - missed) * PERCENT / heard.toDouble()).roundToInt()

    /** Une phrase de plus ; [phrase] n'est gardée que si elle n'est pas comprise et que l'option le permet. */
    fun record(understood: Boolean, phrase: String? = null): Understanding = copy(
        heard = heard + 1,
        missed = missed + if (understood) 0 else 1,
        recent = if (understood ||
            phrase.isNullOrBlank()
        ) {
            recent
        } else {
            (listOf(phrase.take(InputGuard.MAX_TEXT)) + recent).take(KEPT)
        },
    )

    /** « 87 % comprises (130 phrases) », ou « aucune phrase encore ». */
    fun summary(): String {
        val percent = rate ?: return "aucune phrase encore"
        val count = if (heard == 1) "1 phrase" else "$heard phrases"
        return "$percent % comprises ($count, $missed non comprise${if (missed > 1) "s" else ""})"
    }

    companion object {
        const val KEPT = 20
        private const val PERCENT = 100
    }
}
