package com.fasosoft.vera.mobile.changes

import android.content.Context
import com.fasosoft.vera.core.sync.ChangeCheck
import com.fasosoft.vera.core.sync.ChangeSync
import com.fasosoft.vera.mobile.data.CopyStore
import java.time.LocalDate
import kotlinx.serialization.KSerializer

/**
 * Préparer un changement : message à identifiant neuf, empreinte de ce que le téléphone a vu (pour
 * les conflits), même vérification que Vera, puis mise dans la file. Renvoie le motif d'un refus
 * immédiat ([com.fasosoft.vera.core.sync.ChangeStates]) ou rien.
 */
internal object Changes {
    fun <T> submit(context: Context, kind: String, value: T, serializer: KSerializer<T>, label: String): String? {
        val draft = ChangeSync.change(kind, value, serializer, System.currentTimeMillis())
        val change = draft.copy(basis = ChangeSync.basis(draft, CopyStore.copy(context)))
        val refused = ChangeCheck.validate(change, LocalDate.now())
        if (refused == null) ChangeQueue.add(context, PendingChange(change, label))
        return refused
    }
}
