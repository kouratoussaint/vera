package com.fasosoft.vera.mobile.scanner

import com.fasosoft.vera.feature.obd.ElmResponse

/**
 * Relais vers le boîtier qui décode au passage chaque réponse du mode 01 (Vera Mobile 0.10) :
 * les valeurs lues par `ObdClient` comme celles demandées en plus remplissent [values]. [fresh] :
 * ce qui a été lu depuis le dernier [cycle]. Utilisé par le seul fil de lecture.
 */
internal class ValueTap(private val elm: Elm) {
    private val latest = mutableMapOf<Int, Double>()
    private val read = mutableSetOf<Int>()

    val values: Map<Int, Double> get() = latest.toMap()
    val fresh: Set<Int> get() = read

    fun send(command: String): String {
        val answer = elm.send(command)
        val code = command.takeIf { it.length == COMMAND_LENGTH && it.startsWith("01") }?.drop(2)?.toIntOrNull(HEX)
        val value = code?.let(PidCatalog::of)?.let { pid ->
            ElmResponse.payload(answer, "41%02X".format(pid.code))?.let(pid::decode)
        }
        if (code != null && value != null) {
            latest[code] = value
            read += code
        }
        return answer
    }

    /** Demande une valeur en plus (mode 01). */
    fun ask(code: Int) {
        send("01%02X".format(code))
    }

    fun cycle() = read.clear()

    private companion object {
        const val COMMAND_LENGTH = 4
        const val HEX = 16
    }
}

/**
 * Les valeurs à enregistrer à chaque tour, puis quelques autres à tour de rôle pour que toute la
 * liste se renouvelle en quelques secondes ; rend la position suivante du tour de rôle.
 */
internal fun readExtras(tap: ValueTap, readable: List<Pid>, recorded: Set<Int>, cursor: Int): Int {
    val pending = readable.filter { it.code !in tap.fresh }
    pending.filter { it.code in recorded }.forEach { tap.ask(it.code) }
    val others = pending.filter { it.code !in recorded }
    if (others.isEmpty()) return 0
    val start = cursor % others.size
    repeat(minOf(EXTRA_PER_CYCLE, others.size)) { tap.ask(others[(start + it) % others.size].code) }
    return start + EXTRA_PER_CYCLE
}

private const val EXTRA_PER_CYCLE = 4
