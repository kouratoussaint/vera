package com.fasosoft.vera.mobile.scanner

import com.fasosoft.vera.feature.obd.ElmResponse

/**
 * Relais vers le boîtier qui décode au passage chaque réponse du mode 01 (Vera Mobile 0.10) :
 * les valeurs lues par `ObdClient` comme celles demandées en plus remplissent [values]. [fresh] :
 * ce qui a été lu depuis le dernier [cycle]. Utilisé par le seul fil de lecture.
 *
 * 0.10.1, d'après un enregistrement sur la Corolla : une valeur que la voiture fournit mais dont la
 * réponse se perd (6 à 11 % des fois) est redemandée une fois ; et si le boîtier le permet, chaque
 * demande annonce « une seule réponse attendue » (chiffre 1 ajouté), ce qui lui évite d'attendre
 * d'autres calculateurs avant de répondre.
 */
internal class ValueTap(private val elm: Elm) {
    private val latest = mutableMapOf<Int, Double>()
    private val read = mutableSetOf<Int>()
    private var oneAnswer = false

    /** Les PID que la voiture fournit ; seuls ceux-là sont redemandés en cas de réponse perdue. */
    var supported: Set<Int> = emptySet()

    val values: Map<Int, Double> get() = latest.toMap()
    val fresh: Set<Int> get() = read

    fun send(command: String): String {
        val code = command.takeIf { it.length == COMMAND_LENGTH && it.startsWith("01") }?.drop(2)?.toIntOrNull(HEX)
        val wire = if (code != null && oneAnswer) command + ONE else command
        var answer = elm.send(wire)
        var value = decode(code, answer)
        if (code != null && value == null && code in supported) {
            answer = elm.send(wire)
            value = decode(code, answer)
        }
        if (code != null && value != null) {
            latest[code] = value
            read += code
        }
        return answer
    }

    /** Le boîtier comprend-il « une seule réponse attendue » ? Essayé une fois, après la liste des PID. */
    fun probe() {
        oneAnswer = ElmResponse.payload(elm.send("0100$ONE"), "4100") != null
    }

    /** Demande une valeur en plus (mode 01). */
    fun ask(code: Int) {
        send("01%02X".format(code))
    }

    fun cycle() = read.clear()

    /** Une valeur lue autrement qu'en mode 01 (réservoir Toyota, 0.21). */
    fun put(code: Int, value: Double) {
        latest[code] = value
        read += code
    }

    private fun decode(code: Int?, answer: String): Double? = code?.let(PidCatalog::of)?.let { pid ->
        ElmResponse.payload(answer, "41%02X".format(pid.code))?.let(pid::decode)
    }

    private companion object {
        const val COMMAND_LENGTH = 4
        const val HEX = 16
        const val ONE = "1"
    }
}

/**
 * Les valeurs à enregistrer à chaque tour ; si la liste « Toutes les valeurs » est ouverte
 * ([rotate]), quelques autres à tour de rôle pour qu'elle se renouvelle en quelques secondes.
 * Rend la position suivante du tour de rôle.
 */
internal fun readExtras(tap: ValueTap, readable: List<Pid>, recorded: Set<Int>, cursor: Int, rotate: Boolean): Int {
    val pending = readable.filter { it.code !in tap.fresh }
    pending.filter { it.code in recorded }.forEach { tap.ask(it.code) }
    val others = pending.filter { it.code !in recorded }
    if (!rotate || others.isEmpty()) return cursor
    val start = cursor % others.size
    repeat(minOf(EXTRA_PER_CYCLE, others.size)) { tap.ask(others[(start + it) % others.size].code) }
    return start + EXTRA_PER_CYCLE
}

private const val EXTRA_PER_CYCLE = 4
