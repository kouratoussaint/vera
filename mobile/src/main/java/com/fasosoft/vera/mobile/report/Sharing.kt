package com.fasosoft.vera.mobile.report

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.fasosoft.vera.feature.obd.DtcCatalog
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.data.CopyStore
import java.io.File
import java.time.LocalDate

/** Partage d'un fichier de l'appli (rapport PDF, sauvegarde) par la feuille de partage d'Android. */
internal object Sharing {
    /** Fait le rapport (hors du fil principal si possible) et le range dans le cache. */
    fun report(context: Context): File {
        val today = LocalDate.now()
        val report = PhoneReports.build(CopyStore.copy(context), DtcCatalog.loadFrench(), today)
        val dir = File(context.cacheDir, "rapports").also { it.mkdirs() }
        val file = File(dir, "vera-rapport-$today.pdf")
        file.outputStream().use { ReportPdf(report).write(it) }
        return file
    }

    fun share(context: Context, file: File, type: String) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".partage", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType(type)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, file.name)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, context.getString(R.string.share_title)))
    }
}
