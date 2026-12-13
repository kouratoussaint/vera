package com.fasosoft.vera.mobile.backup

import android.content.Context
import android.util.AtomicFile
import androidx.core.content.edit
import com.fasosoft.vera.core.sync.BackupDownload
import com.fasosoft.vera.core.sync.BackupPartial
import java.io.File

/** La sauvegarde de Vera gardée sur le téléphone : son fichier (chiffré par Vera), son nom, sa date. */
internal class SavedBackup(val file: File, val name: String, val sha256: String, val createdAt: Long, val size: Long)

/** Ce qu'il faut demander à Vera à cette liaison : l'empreinte de la copie gardée, et une reprise. */
internal class BackupRequest(val known: String?, val partial: BackupPartial?)

/**
 * Copie de la sauvegarde de Vera (lot M3, protocole 5), dans un dossier privé de l'appli. Elle reste
 * chiffrée par le mot de passe du conducteur : le téléphone la garde sans pouvoir la lire. Demandée
 * au plus une fois toutes les 20 heures (Vera garde la même pendant ce temps), plus tôt pour reprendre
 * un envoi coupé ou à la demande du conducteur.
 */
internal object BackupStore {
    private const val DIR = "sauvegarde"
    private const val PARTIAL = "partielle.bin"
    private const val PREFS = "vera_mobile_sauvegarde"
    private const val EVERY_MS = 20 * 60 * 60 * 1000L

    fun latest(context: Context): SavedBackup? {
        val prefs = prefs(context)
        val file = prefs.getString("nom", null)?.let { File(dir(context), it) }?.takeIf { it.isFile }
        return file?.let {
            SavedBackup(it, it.name, prefs.getString("empreinte", "").orEmpty(), prefs.getLong("date", 0L), it.length())
        }
    }

    /** Motif donné par Vera la dernière fois qu'elle n'avait rien à envoyer (`mot-de-passe`…). */
    fun reason(context: Context): String? = prefs(context).getString("motif", null)

    fun checkedAt(context: Context): Long = prefs(context).getLong("verifie", 0L)

    /** À demander à cette liaison ? [asked] : le conducteur l'a demandé (« Copier maintenant »). */
    fun request(context: Context, now: Long, asked: Boolean): BackupRequest? {
        val partial = partial(context)
        val never = !prefs(context).contains("verifie")
        val due = asked || partial != null || never || now - checkedAt(context) >= EVERY_MS
        return if (due) BackupRequest(latest(context)?.sha256, partial) else null
    }

    /** Hors du fil principal : garde ce que Vera a envoyé. */
    fun store(context: Context, result: BackupDownload, now: Long) {
        val prefs = prefs(context)
        when (result) {
            is BackupDownload.Complete -> {
                val old = latest(context)
                write(File(dir(context), result.info.name), result.bytes)
                if (old != null && old.name != result.info.name) old.file.delete()
                File(dir(context), PARTIAL).delete()
                prefs.edit {
                    putString("nom", result.info.name)
                    putString("empreinte", result.info.sha256)
                    putLong("date", result.info.createdAt)
                    remove("motif")
                    remove("partielle")
                    putLong("verifie", now)
                }
            }
            is BackupDownload.UpToDate -> prefs.edit { putLong("verifie", now).remove("motif") }
            is BackupDownload.Unavailable -> prefs.edit { putLong("verifie", now).putString("motif", result.reason) }
            is BackupDownload.Partial -> {
                write(File(dir(context), PARTIAL), result.partial.bytes)
                prefs.edit { putString("partielle", "${result.partial.sha256}:${result.partial.chunks}") }
            }
        }
    }

    fun clear(context: Context) {
        dir(context).deleteRecursively()
        prefs(context).edit { clear() }
    }

    private fun partial(context: Context): BackupPartial? {
        val parts = prefs(context).getString("partielle", null)?.split(':')?.takeIf { it.size == 2 }
        val file = File(dir(context), PARTIAL).takeIf { it.isFile }
        return if (parts != null && file != null) {
            BackupPartial(parts[0], file.readBytes(), parts[1].toIntOrNull() ?: 0)
        } else {
            null
        }
    }

    private fun write(file: File, bytes: ByteArray) {
        val atomic = AtomicFile(file)
        val out = atomic.startWrite()
        out.write(bytes)
        atomic.finishWrite(out)
    }

    private fun dir(context: Context) = File(context.filesDir, DIR).also { it.mkdirs() }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
