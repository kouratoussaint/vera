package com.fasosoft.vera.core.support

/**
 * Garde des entrées venues d'autres applis (v0.41) : le lecteur de l'autoradio, les diffusions
 * « metachanged » et le service FYT parlent à Vera sans permission. Leurs textes sont coupés à
 * [MAX_TEXT] caractères et un rythme anormal est ignoré ([RateGate]).
 */
object InputGuard {
    const val MAX_TEXT = 200

    /** Au plus ce nombre de chaînes lues dans un message du service FYT. */
    const val MAX_STRINGS = 8

    /** Au plus ce nombre d'entiers lus dans un message du service FYT. */
    const val MAX_INTS = 16

    /** Texte sans caractères de contrôle, coupé à [max] caractères ; null s'il ne reste rien. */
    fun text(value: String?, max: Int = MAX_TEXT): String? = value
        ?.filterNot { it.isISOControl() }
        ?.trim()
        ?.take(max)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

    /** Chaînes d'un message, au plus [MAX_STRINGS], chacune bornée (null garde sa place). */
    fun strings(values: Array<String?>?): Array<String?>? =
        values?.take(MAX_STRINGS)?.map { value -> value?.let { text(it) ?: "" } }?.toTypedArray()

    /** Entiers d'un message, au plus [MAX_INTS]. */
    fun ints(values: IntArray?): IntArray? = values?.take(MAX_INTS)?.toIntArray()

    /** Durée ou position en millisecondes : jamais négative, au plus [MAX_MEDIA_MS] (24 h). */
    fun millis(value: Long): Long = value.coerceIn(0, MAX_MEDIA_MS)

    const val MAX_MEDIA_MS = 24 * 60 * 60 * 1000L
}

/**
 * Rythme admis pour une source : au plus [maxPerWindow] messages par fenêtre de [windowMs]. Au-delà,
 * les messages sont ignorés jusqu'à la fenêtre suivante ; [dropped] compte ceux qui l'ont été.
 */
class RateGate(private val maxPerWindow: Int, private val windowMs: Long) {
    private var windowStart = Long.MIN_VALUE
    private var count = 0

    var dropped = 0L
        private set

    /** Vrai si le message reçu à [now] (ms) est admis. */
    @Synchronized
    fun allow(now: Long): Boolean {
        if (windowStart == Long.MIN_VALUE || now - windowStart >= windowMs || now < windowStart) {
            windowStart = now
            count = 0
        }
        count++
        val admitted = count <= maxPerWindow
        if (!admitted) dropped++
        return admitted
    }
}
