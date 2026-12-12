package com.fasosoft.vera.core.sync

import java.security.SecureRandom
import java.util.Base64

/** Mesures d'une liaison : allers-retours en millisecondes et débit des gros messages. */
class ProbeResult(val roundTripsMs: List<Long>, val bulkBytes: Long, val bulkMs: Long) {
    val medianRoundTripMs: Long get() = LinkStats.median(roundTripsMs)

    /** Débit en kilo-octets par seconde, dans les deux sens additionnés. */
    val kilobytesPerSecond: Long get() = if (bulkMs > 0) bulkBytes * MS_PER_S / bulkMs / BYTES_PER_KB else 0

    private companion object {
        const val MS_PER_S = 1000
        const val BYTES_PER_KB = 1024
    }
}

/**
 * Côté téléphone : quelques petits messages pour l'aller-retour, puis des gros pour le débit.
 * Vera renvoie chaque message tel quel ([LinkResponder]).
 */
object LinkProbe {
    const val PINGS = 5
    const val BULK = 8
    const val BULK_BYTES = 16 * 1024
    private const val NANOS_PER_MS = 1_000_000L

    fun run(
        link: SecureLink,
        pings: Int = PINGS,
        bulk: Int = BULK,
        clock: () -> Long = System::nanoTime,
        random: SecureRandom = SecureRandom(),
    ): ProbeResult {
        val trips = (1..pings).map { seq -> timed(clock) { echo(link, seq, "") } }
        val payload = Base64.getEncoder().encodeToString(ByteArray(BULK_BYTES).also(random::nextBytes))
        val before = link.bytesSent + link.bytesReceived
        val bulkMs = timed(clock) {
            for (index in 1..bulk) echo(link, pings + index, payload)
        }
        return ProbeResult(trips, link.bytesSent + link.bytesReceived - before, bulkMs)
    }

    private fun echo(link: SecureLink, seq: Int, payload: String) {
        link.send(SyncMessage.Ping(seq, payload))
        val pong = link.receive() as? SyncMessage.Pong
        if (pong?.seq != seq || pong.payload != payload) throw SyncException(SyncFailure.PROTOCOL)
    }

    private fun timed(clock: () -> Long, block: () -> Unit): Long {
        val start = clock()
        block()
        return (clock() - start) / NANOS_PER_MS
    }
}
