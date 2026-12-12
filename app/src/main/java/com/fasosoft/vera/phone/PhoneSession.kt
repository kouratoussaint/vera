package com.fasosoft.vera.phone

import android.bluetooth.BluetoothSocket
import android.content.Context
import com.fasosoft.vera.BuildConfig
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.InputGuard
import com.fasosoft.vera.core.sync.Accepted
import com.fasosoft.vera.core.sync.Handshake
import com.fasosoft.vera.core.sync.LinkResponder
import com.fasosoft.vera.core.sync.PairingFlow
import com.fasosoft.vera.core.sync.PairingGate
import com.fasosoft.vera.core.sync.SyncDiff
import com.fasosoft.vera.core.sync.SyncException
import com.fasosoft.vera.core.sync.SyncFailure
import com.fasosoft.vera.core.sync.SyncMessage
import com.fasosoft.vera.data.VeraPreferences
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
 * v0.69 (protocole 2) : à la première liaison d'un QR code, code à 6 chiffres confirmé par le
 * conducteur avant d'enregistrer l'association ; 2 min au plus pour cette étape. v0.70 (protocole 3) :
 * le téléphone demande les données de Vera ([PhoneData], [SyncDiff]) ; v0.71 (protocole 4) : il
 * envoie ses changements ([PhoneChanges]).
 */
internal object PhoneSession {
    private const val MAX_SESSIONS = 2
    private const val HANDSHAKE_S = 20L
    private const val SESSION_S = 300L
    private const val PAIRING_S = 120L
    private const val MILLIS = 1000L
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
        var pairing: PairingAsk? = null
        var linked: String? = null
        try {
            val accepted = Handshake.accept(
                socket.inputStream,
                socket.outputStream,
                { PairedPhones.secret(context, it) },
                ::welcome,
                gate = PairingGate(
                    check = {
                        PairingRules.check(
                            PairedPhones.list(context),
                            it,
                            System.currentTimeMillis() / MILLIS,
                            moving(),
                        )
                    },
                    pairing = { id -> PairedPhones.list(context).any { it.pairId == id && it.pending } },
                ),
            )
            handshakeGuard.cancel(false)
            PhoneLinks.opened(accepted.pairId, socket)
            linked = accepted.pairId
            val name = InputGuard.text(accepted.auth.phoneName).orEmpty().ifBlank { "Téléphone" }
            PhoneLinkState.update { it.copy(accepted = it.accepted + 1) }
            DiagnosticLog.info(Area.TELEPHONE, "Téléphone : liaison chiffrée établie (canal ${channel.label})")
            if (PairedPhones.list(context).any { it.pairId == accepted.pairId && it.pending }) {
                val ask = PairingAsk(accepted.pairId, name, accepted.link.confirmCode)
                pairing = ask
                val refusal = pair(context, socket, accepted, ask)
                pairing = null
                if (refusal != null) {
                    refused(context, ask, refusal)
                    return
                }
            } else {
                PairedPhones.seen(context, accepted.pairId, name)
            }
            LinkResponder.serve(accepted.link, ::report, { pull -> data(context, pull) }) { change ->
                PhoneChanges.receive(context, change)
            }
        } catch (error: SyncException) {
            PhoneLinkState.update { it.copy(refused = it.refused + 1) }
            DiagnosticLog.warn(Area.TELEPHONE, "Téléphone : liaison refusée (${reason(error.reason)})")
        } catch (error: IOException) {
            DiagnosticLog.warn(Area.TELEPHONE, "Téléphone : liaison coupée (${error.javaClass.simpleName})")
        } finally {
            // Association interrompue (liaison coupée, délai) : rien n'est enregistré
            pairing?.let { refused(context, it, PairingFlow.TIMEOUT) }
            linked?.let { PhoneLinks.closed(it, socket) }
            handshakeGuard.cancel(false)
            sessionGuard.cancel(false)
            close(socket)
            PhoneLinkState.update { it.copy(active = active.decrementAndGet()) }
        }
    }

    /**
     * Première liaison d'un QR code : code à 6 chiffres, réponse du conducteur, puis « paired ».
     * Renvoie le motif du refus, ou rien si l'association est enregistrée.
     */
    private fun pair(context: Context, socket: BluetoothSocket, accepted: Accepted, ask: PairingAsk): String? {
        val guard = watchdog.schedule({ close(socket) }, PAIRING_S, TimeUnit.SECONDS)
        var refusal: String? = PairingFlow.WRONG_CODE
        try {
            PhonePairing.begin(ask)
            val saved = PairingFlow.vera(accepted.link) { PhonePairing.await(::moving).also { refusal = it } }
            if (!saved) {
                DiagnosticLog.info(Area.TELEPHONE, "Téléphone : association non confirmée ($refusal)")
                return refusal
            }
            PairedPhones.seen(context, ask.pairId, ask.phoneName)
            PhonePairing.finish(PairingEnd.Paired(ask.phoneName))
            DiagnosticLog.info(Area.TELEPHONE, "Téléphone : association confirmée par le conducteur")
            return null
        } finally {
            guard.cancel(false)
        }
    }

    private fun refused(context: Context, ask: PairingAsk, reason: String) {
        PairedPhones.remove(context, ask.pairId)
        PhonePairing.finish(PairingEnd.Refused(ask.phoneName, reason))
    }

    /** v0.70 (protocole 3) : données demandées par le téléphone ; une ligne au journal, sans les données. */
    private fun data(context: Context, pull: SyncMessage.Pull): List<SyncMessage> {
        val places = pull.places && VeraPreferences(context).phonePlaces
        val messages = SyncDiff.answer(
            PhoneData.read(context, places).sections(places),
            pull,
            System.currentTimeMillis(),
        )
        val sent = messages.sumOf {
            (it as? SyncMessage.Snapshot)?.items?.size
                ?: (it as? SyncMessage.Delta)?.upserts?.size
                ?: 0
        }
        DiagnosticLog.info(Area.TELEPHONE, "Téléphone : synchronisé ($sent élément(s) envoyé(s))")
        PhoneLinkState.update { it.copy(lastSync = System.currentTimeMillis()) }
        return messages
    }

    private fun moving() = !Typing.allowed(VeraState.speed.value.speedKmh)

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
        moving = moving(),
    )

    private fun reason(failure: SyncFailure) = when (failure) {
        SyncFailure.UNKNOWN_PHONE -> "téléphone inconnu ou retiré"
        SyncFailure.BAD_KEY -> "mauvaise clé"
        SyncFailure.VERSION -> "versions différentes"
        SyncFailure.CLOSED -> "coupée pendant la poignée de main"
        SyncFailure.EXPIRED -> "QR code expiré"
        SyncFailure.MOVING -> "association refusée en roulant"
        SyncFailure.FULL -> "déjà trois téléphones associés"
        SyncFailure.DECLINED -> "association non confirmée"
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
