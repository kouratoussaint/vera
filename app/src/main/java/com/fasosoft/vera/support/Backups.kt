package com.fasosoft.vera.support

import android.content.Context
import android.os.Environment
import android.os.storage.StorageManager
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.BackupFiles
import com.fasosoft.vera.core.support.BackupFormat
import com.fasosoft.vera.core.support.BackupKey
import com.fasosoft.vera.core.sync.PhoneCopy
import com.fasosoft.vera.phone.PairedPhones
import com.fasosoft.vera.phone.PhoneChanges
import com.fasosoft.vera.phone.PhoneData
import com.fasosoft.vera.service.VeraState
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Issue d'une sauvegarde. */
enum class BackupResult { DONE, NO_PASSWORD, NO_STORAGE, FAILED }

/**
 * Sauvegarde chiffrée (F30) : carnets, compteurs, fiches, conducteurs et réglages, sur la clé
 * USB ou la carte SD branchée, une fois par jour au plus, sans rien demander. Les 7 dernières
 * sont gardées, dans le dossier de Vera sur la clé (`Android/data/com.fasosoft.vera/files`).
 */
object Backups {
    private const val KEEP = 7
    private const val EVERY_MS = 20 * 60 * 60 * 1_000L
    private const val DATABASE_PREFIX = "vera-suivi"
    private const val PREFS_PREFIX = "vera"
    private val mutex = Mutex()

    /** Sauvegarde automatique, si un mot de passe est choisi et la dernière date de plus de 20 heures. */
    suspend fun autoIfDue(context: Context): BackupResult? {
        val last = BackupKeys.last(context)?.first?.toEpochMilli() ?: 0L
        val due = BackupKeys.isSet(context) && System.currentTimeMillis() - last >= EVERY_MS
        return if (due && removableDirs(context).isNotEmpty()) toRemovable(context) else null
    }

    /** Sauvegarde sur chaque clé ou carte branchée. */
    suspend fun toRemovable(context: Context): BackupResult = mutex.withLock {
        val key = BackupKeys.load(context) ?: return BackupResult.NO_PASSWORD
        val dirs = removableDirs(context)
        if (dirs.isEmpty()) return BackupResult.NO_STORAGE
        val data = encrypted(context, key) ?: return BackupResult.FAILED
        val written = withContext(Dispatchers.IO) { dirs.filter { write(it, data) } }
        if (written.isEmpty()) return BackupResult.FAILED
        BackupKeys.markDone(context, written.joinToString { volumeName(context, it) })
        DiagnosticLog.info(Area.APP, "Sauvegarde écrite sur ${written.size} support(s)")
        BackupResult.DONE
    }

    /** Sauvegarde dans un fichier choisi par le conducteur. */
    suspend fun toStream(context: Context, output: OutputStream, place: String): BackupResult = mutex.withLock {
        val key = BackupKeys.load(context) ?: return BackupResult.NO_PASSWORD
        val data = encrypted(context, key) ?: return BackupResult.FAILED
        val ok = withContext(Dispatchers.IO) { runCatching { output.write(data) }.isSuccess }
        if (ok) BackupKeys.markDone(context, place)
        if (ok) BackupResult.DONE else BackupResult.FAILED
    }

    /** v0.47 : la sauvegarde chiffrée du moment, pour Google Drive ; `null` sans mot de passe. */
    suspend fun bytes(context: Context): ByteArray? = mutex.withLock {
        BackupKeys.load(context)?.let { encrypted(context, it) }
    }

    /** Dossiers de Vera sur les clés USB et cartes SD montées ; ils ne demandent aucune autorisation. */
    fun removableDirs(context: Context): List<File> = context.getExternalFilesDirs(null).filterNotNull().filter {
        runCatching {
            Environment.isExternalStorageRemovable(it) &&
                Environment.getExternalStorageState(it) == Environment.MEDIA_MOUNTED
        }.getOrDefault(false)
    }

    /** « Carte SD SanDisk », « Clé USB »… tel qu'Android nomme le support. */
    fun volumeName(context: Context, dir: File): String =
        context.getSystemService(StorageManager::class.java)?.getStorageVolume(dir)?.getDescription(context)
            ?: dir.path

    /** Fichiers à sauvegarder : bases des véhicules et réglages, jamais la clé de sauvegarde ni le journal. */
    fun files(context: Context): List<Pair<String, File>> {
        val databases = context.getDatabasePath(DATABASE_PREFIX).parentFile?.listFiles().orEmpty()
            .filter { it.name.startsWith(DATABASE_PREFIX) && it.name.endsWith(".db") }
            .map { "databases/${it.name}" to it }
        val prefs = File(context.applicationInfo.dataDir, "shared_prefs").listFiles().orEmpty()
            .filter { it.name.startsWith(PREFS_PREFIX) && it.name.endsWith(".xml") }
            .filter { it.name != "${BackupKeys.FILE}.xml" }
            // v0.47 : la liaison Google Drive reste propre à cet autoradio
            .filter { it.name != "${DriveTokens.FILE}.xml" }
            // v0.42 : les phrases non comprises restent sur l'autoradio
            .filter { it.name != "${UnderstandingRecord.FILE}.xml" }
            // v0.67 : les téléphones associés (et leurs secrets) restent propres à cet autoradio
            .filter { it.name != "${PairedPhones.FILE}.xml" }
            // v0.71 : les changements reçus des téléphones aussi
            .filter { it.name != "${PhoneChanges.FILE}.xml" }
            .map { "shared_prefs/${it.name}" to it }
        return databases + prefs
    }

    private suspend fun encrypted(context: Context, key: BackupKey): ByteArray? = try {
        // Le journal de la base active est vidé dans son fichier avant la copie
        VeraState.followUp.checkpoint()
        withContext(Dispatchers.IO) {
            val files = files(context).associate { (name, file) -> name to file.readBytes() }
            BackupFormat.encrypt(files + phoneCopy(context), key)
        }
    } catch (error: IOException) {
        DiagnosticLog.error(Area.APP, "Sauvegarde impossible", error)
        null
    }

    /**
     * v0.75 (demande 1, lot M4) : les données du véhicule actif au format de Vera Mobile, sans
     * positions, pour les lire sur le téléphone depuis Google Drive. Ignorée par la restauration ;
     * si elle ne se construit pas, la sauvegarde part sans elle.
     */
    private fun phoneCopy(context: Context): Map<String, ByteArray> = runCatching {
        val text = PhoneCopy.full(PhoneData.read(context, places = false), System.currentTimeMillis())
        mapOf(BackupFormat.PHONE_COPY to text.toByteArray())
    }.getOrElse {
        DiagnosticLog.warn(Area.APP, "Sauvegarde : copie pour le téléphone impossible (${it.javaClass.simpleName})")
        emptyMap()
    }

    /** Écrit puis renomme : une clé retirée en pleine écriture ne laisse pas de fichier à moitié écrit. */
    private fun write(dir: File, data: ByteArray): Boolean = try {
        val target = File(dir, BackupFiles.name(LocalDate.now()))
        val temp = File(dir, "${target.name}.tmp")
        temp.writeBytes(data)
        if (!temp.renameTo(target)) {
            target.delete()
            temp.renameTo(target)
        }
        BackupFiles.outdated(dir.list().orEmpty().toList(), KEEP).forEach { File(dir, it).delete() }
        true
    } catch (error: IOException) {
        DiagnosticLog.error(Area.APP, "Écriture de la sauvegarde impossible", error)
        false
    }
}
