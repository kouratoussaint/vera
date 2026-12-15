package com.fasosoft.vera.phone

import android.content.Context
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.sync.LinkHandlers
import com.fasosoft.vera.core.sync.SyncDiff
import com.fasosoft.vera.core.sync.SyncMessage
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.support.DiagnosticLog

/** Ce que Vera répond sur une liaison établie avec un téléphone (protocoles 3 à 5). */
internal object PhoneAnswers {
    /**
     * Réponses de Vera au téléphone [pairId] : données (3), changements (4), sauvegarde chiffrée vers
     * le téléphone et retour (5), retrait de son association à sa demande (6).
     */
    fun handlers(context: Context, pairId: String, name: String, report: (String) -> Unit) = LinkHandlers(
        onReport = report,
        onPull = { pull -> data(context, pull) },
        onChange = { change -> PhoneChanges.receive(context, change, pairId) },
        onBackup = { pull -> PhoneBackup.answer(context, pull) },
        receiver = PhoneBackup.receiver(context),
        onForget = { PhoneForget.requested(context, pairId, name) },
    )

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
}
