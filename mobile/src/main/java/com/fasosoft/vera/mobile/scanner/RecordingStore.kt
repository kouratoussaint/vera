package com.fasosoft.vera.mobile.scanner

import android.content.Context
import com.fasosoft.vera.feature.obd.EngineReadings
import java.io.File
import java.io.IOException
import java.io.Writer
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Un enregistrement gardé sur le téléphone, avec son résumé. */
internal data class Recording(val file: File, val summary: RecordingSummary)

/** L'enregistrement en cours : relevés écrits au fil de l'eau ; [points] et [startAt] pour l'écran. */
internal class RecordingRun(
    val file: File,
    private val writer: Writer,
    val startAt: Long,
    private val extras: List<Pid> = emptyList(),
) {
    var points = 0
        private set

    @Synchronized
    fun append(at: Long, readings: EngineReadings, values: Map<Int, Double> = emptyMap()): Boolean {
        if (file.length() > RecordingStore.MAX_BYTES) return false
        writer.write(RecordingCsv.line(at, readings, extras.map { it to values[it.code] }))
        writer.write("\n")
        writer.flush()
        points++
        return true
    }

    @Synchronized
    fun close() = runCatching { writer.close() }
}

/**
 * Enregistrements du boîtier (Vera Mobile 0.9) : dossier privé `enregistrements_obd/`, un fichier
 * CSV chacun, 30 au plus (les plus anciens partent), 5 Mo au plus chacun. Ils restent sur le
 * téléphone tant qu'on ne les partage pas ; ils ne vont ni à Vera ni dans les sauvegardes.
 */
internal object RecordingStore {
    const val DIR = "enregistrements_obd"
    const val MAX_BYTES = 5L * 1024 * 1024
    private const val MAX_FILES = 30
    private val name = DateTimeFormatter.ofPattern("yyyy-MM-dd-HH'h'mm-ss", Locale.ROOT)

    fun dir(context: Context) = File(context.filesDir, DIR).apply { mkdirs() }

    /** Nouveau fichier ; [extras] : les valeurs en plus, une colonne chacune après les colonnes habituelles. */
    fun start(context: Context, at: Long, extras: List<Pid> = emptyList()): RecordingRun {
        val stamp = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).format(name)
        val file = File(dir(context), "obd-$stamp.csv")
        val writer = file.bufferedWriter()
        try {
            writer.write(RecordingCsv.header(extras))
            writer.write("\n")
        } catch (error: IOException) {
            writer.close()
            throw error
        }
        trim(context)
        return RecordingRun(file, writer, at, extras)
    }

    /** Du plus récent au plus ancien ; un enregistrement sans relevé est effacé. */
    fun list(context: Context): List<Recording> = files(context).mapNotNull { file ->
        val summary = file.useLines { RecordingCsv.summary(it) }
        if (summary.points == 0 && file.lastModified() < System.currentTimeMillis() - EMPTY_GRACE_MS) {
            file.delete()
            null
        } else {
            Recording(file, summary)
        }
    }

    fun delete(file: File) = file.delete()

    private fun files(context: Context) = dir(context).listFiles { f -> f.name.endsWith(".csv") }.orEmpty()
        .sortedByDescending { it.name }

    private fun trim(context: Context) = files(context).drop(MAX_FILES).forEach { it.delete() }

    private const val EMPTY_GRACE_MS = 60_000L
}
