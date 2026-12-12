package com.fasosoft.vera.mobile

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import com.fasosoft.vera.core.sync.Handshake
import com.fasosoft.vera.core.sync.LinkAttempt
import com.fasosoft.vera.core.sync.LinkProbe
import com.fasosoft.vera.core.sync.LinkStats
import com.fasosoft.vera.core.sync.PairingCode
import com.fasosoft.vera.core.sync.SyncException
import com.fasosoft.vera.core.sync.SyncFailure
import com.fasosoft.vera.core.sync.SyncMessage
import java.io.IOException

/**
 * Essai de liaison (lot M0) : une tentative = trouver l'autoradio, ouvrir la prise, poignée de main
 * chiffrée, mesures, fin polie. La dernière tentative d'un essai envoie le compte rendu à Vera, qui
 * l'écrit dans son journal. À appeler hors du fil principal.
 */
internal class LinkBench(private val context: Context, private val code: PairingCode) {
    private val connector = VeraConnector(context)

    /** Une tentative ; [report] donne le compte rendu à envoyer à Vera une fois les mesures faites. */
    fun attempt(report: ((LinkAttempt) -> String)? = null): Pair<LinkAttempt, SyncMessage.Welcome?> {
        val start = SystemClock.elapsedRealtime()
        return try {
            val connection = connector.connect(code)
            try {
                val (link, welcome) = Handshake.connect(
                    connection.socket.inputStream,
                    connection.socket.outputStream,
                    code.credentials(),
                    SyncMessage.Auth(phoneName(), BuildConfig.VERSION_NAME),
                )
                val ready = SystemClock.elapsedRealtime() - start
                val probe = LinkProbe.run(link)
                val attempt =
                    LinkAttempt(true, connection.channel, ready, probe.medianRoundTripMs, probe.kilobytesPerSecond)
                report?.let { link.send(SyncMessage.Report(it(attempt))) }
                link.close()
                attempt to welcome
            } finally {
                runCatching { connection.socket.close() }
            }
        } catch (error: SyncException) {
            LinkAttempt(false, failure = reason(error.reason)) to null
        } catch (error: ConnectException) {
            LinkAttempt(false, failure = error.message) to null
        } catch (_: IOException) {
            LinkAttempt(false, failure = "liaison coupée") to null
        }
    }

    /** [count] tentatives, une pause entre chacune pour laisser le Bluetooth se libérer. */
    fun run(count: Int, audio: AudioWatch, progress: (List<LinkAttempt>) -> Unit): List<LinkAttempt> {
        val attempts = mutableListOf<LinkAttempt>()
        repeat(count) { index ->
            val last = index == count - 1
            val (attempt, _) = attempt(
                if (last) {
                    { final -> LinkStats.summary(attempts + final) + " · " + audio.stop() }
                } else {
                    null
                },
            )
            attempts += attempt
            audio.sample()
            progress(attempts.toList())
            if (!last) SystemClock.sleep(PAUSE_MS)
        }
        return attempts
    }

    private fun phoneName(): String =
        Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME) ?: Build.MODEL

    private fun reason(failure: SyncFailure) = when (failure) {
        SyncFailure.UNKNOWN_PHONE -> "téléphone inconnu de Vera (associer de nouveau)"
        SyncFailure.BAD_KEY -> "mauvaise clé"
        SyncFailure.VERSION -> "versions différentes (mettre à jour)"
        SyncFailure.CLOSED -> "liaison coupée par Vera"
        else -> "message illisible"
    }

    companion object {
        const val PAUSE_MS = 1_500L
    }
}
