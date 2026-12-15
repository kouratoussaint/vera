package com.fasosoft.vera.phone

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.support.DiagnosticLog
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Retirer un téléphone associé (v0.80, demande 3 de « Dev Vera Mobile », ADR 0048) : secret effacé,
 * place libérée, changements en attente de ce téléphone abandonnés. Par « Retirer » sur l'écran
 * Téléphones associés, ou à la demande du téléphone (`forget`, protocole 6), même en roulant :
 * retirer ne touche à rien d'autre. Journal : le fait seulement, jamais le nom.
 */
internal object PhoneForget {
    private val main = Handler(Looper.getMainLooper())
    private val removed = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** Nom des téléphones retirés à leur demande (écran Téléphones associés ouvert). */
    val byPhone: SharedFlow<String> = removed.asSharedFlow()

    /** Retire l'association ; renvoie le nombre de changements en attente abandonnés. */
    fun remove(context: Context, pairId: String): Int {
        PairedPhones.remove(context, pairId)
        val dropped = PhoneChanges.abandon(context, pairId)
        val app = context.applicationContext
        main.post { if (!PairedPhones.any(app)) PhoneServer.stop() }
        return dropped
    }

    /** `forget` reçu du téléphone [pairId] : vrai si l'association est retirée. */
    fun requested(context: Context, pairId: String, name: String): Boolean = runCatching {
        val dropped = remove(context, pairId)
        DiagnosticLog.info(
            Area.TELEPHONE,
            "Téléphone : association retirée à la demande du téléphone " +
                "($dropped changement(s) en attente abandonné(s))",
        )
        removed.tryEmit(name)
    }.onFailure { DiagnosticLog.error(Area.TELEPHONE, "Téléphone : retrait demandé par le téléphone impossible", it) }
        .isSuccess
}
