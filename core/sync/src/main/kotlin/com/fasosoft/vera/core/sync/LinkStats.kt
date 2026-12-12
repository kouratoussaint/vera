package com.fasosoft.vera.core.sync

/** Une tentative de connexion de l'essai de liaison, mesurée par le téléphone. */
data class LinkAttempt(
    val ok: Boolean,
    val channel: String? = null,
    val connectMs: Long = 0,
    val roundTripMs: Long? = null,
    val kilobytesPerSecond: Long? = null,
    val failure: String? = null,
)

/** Bilan d'un essai de liaison (lot M0 : 20 connexions sur 20 attendues). */
object LinkStats {
    const val TARGET = 20
    private const val MS_PER_S = 1000.0

    fun median(values: List<Long>): Long {
        if (values.isEmpty()) return 0
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2
    }

    fun succeeded(attempts: List<LinkAttempt>) = attempts.count { it.ok }

    /** Canaux utilisés (« ouvert ×19, appairé ×1 »). */
    fun channels(attempts: List<LinkAttempt>): String = attempts.filter { it.ok }
        .groupingBy { it.channel ?: "?" }.eachCount()
        .entries.joinToString(", ") { "${it.key} ×${it.value}" }

    /** Raisons des échecs, les plus fréquentes d'abord. */
    fun failures(attempts: List<LinkAttempt>): String = attempts.mapNotNull { it.failure }
        .groupingBy { it }.eachCount()
        .entries.sortedByDescending { it.value }
        .joinToString(", ") { "${it.key} ×${it.value}" }

    /** « Essai de liaison : 20/20 · connexion 0,9 s (médiane), 1,6 s (max) · aller-retour 42 ms · 58 ko/s ». */
    fun summary(attempts: List<LinkAttempt>): String {
        val ok = attempts.filter { it.ok }
        val parts = mutableListOf("Essai de liaison : ${ok.size}/${attempts.size}")
        if (ok.isNotEmpty()) {
            val connect = ok.map { it.connectMs }
            parts += "connexion ${seconds(median(connect))} s (médiane), ${seconds(connect.max())} s (max)"
            parts += "aller-retour ${median(ok.mapNotNull { it.roundTripMs })} ms"
            parts += "${median(ok.mapNotNull { it.kilobytesPerSecond })} ko/s"
            parts += "canal ${channels(attempts)}"
        }
        failures(attempts).takeIf { it.isNotEmpty() }?.let { parts += "échecs : $it" }
        return parts.joinToString(" · ")
    }

    private fun seconds(ms: Long) = "%.1f".format(java.util.Locale.FRANCE, ms / MS_PER_S)
}
