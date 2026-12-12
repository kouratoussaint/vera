package com.fasosoft.vera.mobile.pairing

import androidx.annotation.StringRes
import com.fasosoft.vera.core.sync.PairingCode
import com.fasosoft.vera.core.sync.SyncException
import com.fasosoft.vera.core.sync.SyncFailure
import com.fasosoft.vera.mobile.ConnectException
import com.fasosoft.vera.mobile.ConnectProblem
import com.fasosoft.vera.mobile.R

/**
 * Pourquoi l'association ou la liaison n'a pas marché, en une phrase pour l'écran d'échec
 * (maquette MobileEchec) ou le bandeau « hors de portée » (maquette MobileHorsPortee).
 */
internal enum class Problem(@StringRes val text: Int) {
    EXPIRED(R.string.problem_expired),
    MOVING(R.string.problem_moving),
    FULL(R.string.problem_full),
    DECLINED(R.string.problem_declined),
    MISMATCH(R.string.problem_mismatch),
    UNKNOWN(R.string.problem_unknown),
    VERSION(R.string.problem_version),
    BLUETOOTH_OFF(R.string.problem_bluetooth_off),
    NOT_FOUND(R.string.problem_not_found),
    UNREACHABLE(R.string.problem_unreachable),
    LOST(R.string.problem_lost),
    WRONG_QR(R.string.problem_wrong_qr),
    ;

    companion object {
        /** Avant toute liaison : le QR code est-il celui de Vera (protocole 2) et encore valable ? */
        fun beforeLink(code: PairingCode?, nowSeconds: Long): Problem? = when {
            code == null -> WRONG_QR
            code.expired(nowSeconds) -> EXPIRED
            else -> null
        }

        fun of(error: Throwable): Problem = when (error) {
            is SyncException -> of(error.reason)
            is ConnectException -> of(error.problem)
            else -> LOST
        }

        fun of(failure: SyncFailure): Problem = when (failure) {
            SyncFailure.EXPIRED -> EXPIRED
            SyncFailure.MOVING -> MOVING
            SyncFailure.FULL -> FULL
            SyncFailure.DECLINED -> DECLINED
            // Mauvais secret : pour Vera, ce téléphone n'est pas (ou plus) associé
            SyncFailure.UNKNOWN_PHONE, SyncFailure.BAD_KEY -> UNKNOWN
            SyncFailure.VERSION -> VERSION
            else -> LOST
        }

        private fun of(problem: ConnectProblem): Problem = when (problem) {
            ConnectProblem.BLUETOOTH_OFF -> BLUETOOTH_OFF
            ConnectProblem.NOT_FOUND -> NOT_FOUND
            ConnectProblem.REFUSED -> UNREACHABLE
        }
    }
}
