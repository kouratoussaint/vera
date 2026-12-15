package com.fasosoft.vera.mobile

import android.content.Context
import com.fasosoft.vera.mobile.backup.BackupStore
import com.fasosoft.vera.mobile.changes.ChangeQueue
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.VeraVersion
import com.fasosoft.vera.mobile.remote.DriveAccount

/**
 * Dev Vera Mobile, Vera Mobile 0.15 : « Oublier cette Vera », une seule façon de faire depuis
 * Réglages et depuis l'essai de la liaison. Efface du téléphone la liaison, la copie des données
 * (et sa clé), les changements en attente, la copie de la sauvegarde, Google Drive (compte relié,
 * mot de passe retenu et historique) et, depuis 0.16, la version de Vera. Restent la photo et les
 * réglages de l'appli, et les enregistrements du boîtier, qui ne viennent pas de Vera.
 */
internal object Forget {
    fun all(context: Context) {
        PairingStore.forget(context)
        CopyStore.clear(context)
        ChangeQueue.clear(context)
        BackupStore.clear(context)
        DriveAccount.unlink(context)
        VeraVersion.clear(context)
    }
}
