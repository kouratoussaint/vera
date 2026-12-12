package com.fasosoft.vera.phone

import com.fasosoft.vera.core.sync.PairingFlow
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/** Un téléphone qui vient de scanner le QR code : son nom et le code à 6 chiffres de la séance. */
data class PairingAsk(val pairId: String, val phoneName: String, val code: String)

/** Fin d'une association : faite, ou refusée avec le motif de [PairingFlow]. */
sealed interface PairingEnd {
    data class Paired(val phoneName: String) : PairingEnd

    data class Refused(val phoneName: String, val reason: String) : PairingEnd
}

/**
 * Entre la liaison (fil de la séance) et l'écran « Téléphones associés » (v0.69) : la séance
 * demande, l'écran montre le code, le conducteur répond « Oui » ou « Non ». En mémoire seulement ;
 * ni le nom ni le code ne vont au journal.
 */
object PhonePairing {
    private const val POLL_S = 1L
    private const val ANSWER_S = 90L

    private val asking = MutableStateFlow<PairingAsk?>(null)
    val ask: StateFlow<PairingAsk?> = asking.asStateFlow()

    private val ends = MutableSharedFlow<PairingEnd>(extraBufferCapacity = 4)
    val ended: SharedFlow<PairingEnd> = ends.asSharedFlow()

    @Volatile private var answer = CompletableFuture<String?>()

    /** La séance montre le code au conducteur ; sa réponse peut venir avant le « confirm » du téléphone. */
    internal fun begin(request: PairingAsk) {
        answer = CompletableFuture()
        asking.value = request
    }

    /** Réponse du conducteur : « Oui, associer » ou « Non ». */
    fun answer(yes: Boolean) {
        answer.complete(if (yes) null else PairingFlow.DECLINED)
    }

    /** La voiture roule, ou l'écran abandonne : l'association en cours est refusée avec [reason]. */
    fun cancel(reason: String) {
        answer.complete(reason)
    }

    /** Côté séance : attend la réponse du conducteur ; la voiture qui roule l'annule. */
    internal fun await(moving: () -> Boolean): String? {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(ANSWER_S)
        var result: String? = PairingFlow.TIMEOUT
        var waiting = true
        while (waiting) {
            try {
                result = if (moving()) PairingFlow.MOVING else answer.get(POLL_S, TimeUnit.SECONDS)
                waiting = false
            } catch (_: TimeoutException) {
                waiting = System.nanoTime() <= deadline
            }
        }
        return result
    }

    internal fun finish(end: PairingEnd) {
        asking.value = null
        ends.tryEmit(end)
    }
}
