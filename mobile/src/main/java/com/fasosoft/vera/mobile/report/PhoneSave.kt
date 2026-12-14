package com.fasosoft.vera.mobile.report

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import androidx.activity.result.contract.ActivityResultContracts
import com.fasosoft.vera.mobile.ui.Results
import java.io.File

/**
 * Dev Vera Mobile, Vera Mobile 0.12 (planche MobileEnregistrer) : « Enregistrer sur le téléphone ».
 * La fenêtre d'Android s'ouvre sur Téléchargements, le nom du fichier déjà proposé ; on choisit le
 * dossier, l'appli y copie le fichier. Aucune autorisation à donner, et le fichier reste même si
 * l'appli est désinstallée. Annulé : rien ne se passe.
 */
internal object PhoneSave {
    /** Le dossier Téléchargements du téléphone, proposé d'abord (le téléphone peut l'ignorer). */
    val DOWNLOADS: Uri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Download")

    /** [done] dit si le fichier est copié ; il n'est pas appelé si on annule. */
    fun save(context: Context, file: File, type: String, done: (Boolean) -> Unit) {
        val launched = Results.launch(context, Contract(type), file.name) { uri ->
            if (uri != null) copy(context, file, uri, done)
        }
        if (!launched) done(false)
    }

    private fun copy(context: Context, file: File, uri: Uri, done: (Boolean) -> Unit) {
        val resolver = context.contentResolver
        val main = Handler(Looper.getMainLooper())
        Thread {
            val ok = runCatching {
                checkNotNull(resolver.openOutputStream(uri)).use { out -> file.inputStream().use { it.copyTo(out) } }
            }.isSuccess
            main.post { done(ok) }
        }.start()
    }

    /** La demande de création de fichier, ouverte sur Téléchargements. */
    class Contract(type: String) : ActivityResultContracts.CreateDocument(type) {
        override fun createIntent(context: Context, input: String): Intent =
            super.createIntent(context, input).putExtra(DocumentsContract.EXTRA_INITIAL_URI, DOWNLOADS)
    }
}
