package com.fasosoft.vera.phone

import android.bluetooth.BluetoothSocket
import android.content.Context
import com.fasosoft.vera.BuildConfig
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.InputGuard
import com.fasosoft.vera.core.sync.Handshake
import com.fasosoft.vera.core.sync.LinkResponder
import com.fasosoft.vera.core.sync.SyncException
import com.fasosoft.vera.core.sync.SyncFailure
import com.fasosoft.vera.core.sync.SyncMessage
import com.fasosoft.vera.feature.speed.Typing
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.support.DiagnosticLog
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * Une liaison avec Vera Mobile (v0.67, lot M0) : poignée de main chiffrée, puis réponses aux
 * mesures du téléphone et compte rendu d'essai au journal. Deux liaisons au plus à la fois ;
 * 20 s pour la poignée de main, 5 min par liaison. Aucune donnée du conducteur ne passe encore.
 */
internal object PhoneSession {
    private const val MAX_SESSIONS = 2
    private const val HANDSHAKE_S = 20L
    private const val SESSION_S = 300L
    private val active = AtomicInteger()
    private val watchdog = Executors.newSingleThreadScheduledExecutor { Thread(it, "vera-liaison-garde") }

    fun start(context: Context, socket: BluetoothSocket, channel: PhoneChannel) {
        if (active.incrementAndGet() > MAX_SESSIONS) {
            active.decrementAndGet()
            close(socket)
            return
        }
        PhoneLinkState.update { it.copy(active = active.get()) }
        thread(name = "vera-liaison-seance") { serve(context, socket, channel) }
    }

    private fun serve(context: Context, socket: BluetoothSocket, channel: PhoneChannel) {
        val handshakeGuard = watchdog.schedule({ close(socket) }, HANDSHAKE_S, TimeUnit.SECONDS)
        val sessionGuard = watchdog.schedule({ close(socket) }, SESSION_S, TimeUnit.SECONDS)
        try {
            val accepted = Handshake.accept(
                socket.inputStream,
                socket.outputStream,
                { PairedPhones.secret(context, it) },
                ::welcome,
            )
            handshakeGuard.cancel(false)
            PairedPhones.seen(context, accepted.pairId, InputGuard.text(accepted.auth.phoneName).orEmpty())
            PhoneLinkState.update { it.copy(accepted = it.accepted + 1) }
            DiagnosticLog.info(Area.TELEPHONE, "Téléphone : liaison chiffrée établie (canal ${channel.label})")
            LinkResponder.serve(accepted.link, ::report)
        } catch (error: SyncException) {
            PhoneLinkState.update { it.copy(refused = it.refused + 1) }
            DiagnosticLog.warn(Area.TELEPHONE, "Téléphone : liaison refusée (${reason(error.reason)})")
        } catch (error: IOException) {
            DiagnosticLog.warn(Area.TELEPHONE, "Téléphone : liaison coupée (${error.javaClass.simpleName})")
        } finally {
            handshakeGuard.cancel(false)
            sessionGuard.cancel(false)
            close(socket)
            PhoneLinkState.update { it.copy(active = active.decrementAndGet()) }
        }
    }

    /** Compte rendu d'essai envoyé par le téléphone : une ligne de journal, sans caractère de contrôle. */
    private fun report(text: String) {
        val line = InputGuard.text(text, LinkResponder.MAX_REPORT) ?: return
        DiagnosticLog.info(Area.TELEPHONE, "Téléphone : $line")
        PhoneLinkState.update { it.copy(lastReport = line) }
    }

    private fun welcome() = SyncMessage.Welcome(
        veraName = "Vera",
        veraVersion = BuildConfig.VERSION_NAME,
        // En roulant, la liaison ne fait que lire (réglages appliqués à l'arrêt, à partir du lot M2)
        moving = !Typing.allowed(VeraState.speed.value.speedKmh),
    )

    private fun reason(failure: SyncFailure) = when (failure) {
        SyncFailure.UNKNOWN_PHONE -> "téléphone inconnu ou retiré"
        SyncFailure.BAD_KEY -> "mauvaise clé"
        SyncFailure.VERSION -> "versions différentes"
        SyncFailure.CLOSED -> "coupée pendant la poignée de main"
        else -> "message illisible"
    }

    private fun close(socket: BluetoothSocket) {
        try {
            socket.close()
        } catch (_: IOException) {
            // Déjà fermée
        }
    }
}
