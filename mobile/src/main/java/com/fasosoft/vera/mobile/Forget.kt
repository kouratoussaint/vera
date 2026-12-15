package com.fasosoft.vera.mobile

import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.lifecycleScope
import com.fasosoft.vera.mobile.backup.BackupStore
import com.fasosoft.vera.mobile.changes.ChangeQueue
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.VeraVersion
import com.fasosoft.vera.mobile.pairing.PairingSession
import com.fasosoft.vera.mobile.remote.DriveAccount
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dev Vera Mobile, Vera Mobile 0.15 : « Oublier cette Vera », une seule façon de faire depuis
 * Réglages et depuis l'essai de la liaison. Efface du téléphone la liaison, la copie des données
 * (et sa clé), les changements en attente, la copie de la sauvegarde, Google Drive (compte relié,
 * mot de passe retenu et historique) et, depuis 0.16, la version de Vera. Restent la photo et les
 * réglages de l'appli, et les enregistrements du boîtier, qui ne viennent pas de Vera.
 * Depuis 0.17 (Vera 0.80, protocole 6) : d'abord, si Vera est à portée, elle retire ce téléphone.
 */
internal object Forget {
    /** Demande à Vera de retirer ce téléphone (sur un fil) ; remplaçable dans les essais. */
    @VisibleForTesting
    var remote: (Context) -> Boolean = ::ask

    /**
     * Après la confirmation : Vera retire ce téléphone si elle répond, puis tout est effacé, qu'elle
     * ait répondu ou non, et l'appli revient à l'association avec le message qui convient.
     */
    fun run(activity: ComponentActivity, toast: (CharSequence) -> Unit) {
        toast(activity.getString(R.string.forget_asking))
        activity.lifecycleScope.launch {
            val removed = withContext(Dispatchers.IO) { remote(activity) }
            all(activity)
            val next = Intent(activity, PairingActivity::class.java)
                .putExtra(PairingActivity.EXTRA_FORGOTTEN, removed)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK)
            activity.startActivity(next)
            activity.finish()
        }
    }

    fun all(context: Context) {
        PairingStore.forget(context)
        CopyStore.clear(context)
        ChangeQueue.clear(context)
        BackupStore.clear(context)
        DriveAccount.unlink(context)
        VeraVersion.clear(context)
    }

    /** Liaison courte et `forget` ; faux si Vera est hors de portée, trop ancienne ou a refusé. */
    private fun ask(context: Context): Boolean {
        val code = PairingStore.load(context) ?: return false
        return try {
            PairingSession(context).forget(code)
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
