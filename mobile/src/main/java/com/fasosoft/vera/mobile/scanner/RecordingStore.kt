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

/** Ce que devient l'enregistrement après un relevé. */
internal enum class RunEnd {
    /** On continue. */
    KEEP,

    /** Fichier plein (5 Mo). */
    FULL,

    /** Moteur coupé depuis une minute après avoir tourné (0.11). */
    ENGINE_OFF,
}

/** Les colonnes d'un enregistrement : habituelles gardées (0.11) et valeurs en plus (0.10). */
internal class RunColumns(val columns: List<Column> = Column.entries, val extras: List<Pid> = emptyList())

/** L'enregistrement en cours : relevés écrits au fil de l'eau ; [points] et [startAt] pour l'écran. */
internal class RecordingRun(
    val file: File,
    private val writer: Writer,
    val startAt: Long,
    private val layout: RunColumns = RunColumns(),
) {
    var points = 0
        private set
    private var engineSeen = false
    private var offSince: Long? = null

    /** Écrit un relevé ; dit s'il faut s'arrêter (fichier plein, moteur coupé depuis une minute). */
    @Synchronized
    fun write(at: Long, readings: EngineReadings, values: Map<Int, Double> = emptyMap()): RunEnd {
        if (file.length() > RecordingStore.MAX_BYTES) return RunEnd.FULL
        val extras = layout.extras.map { it to values[it.code] }
        writer.write(RecordingCsv.line(at, readings, layout.columns, extras))
        writer.write("\n")
        writer.flush()
        points++
        return if (engineStopped(readings.rpm, at)) RunEnd.ENGINE_OFF else RunEnd.KEEP
    }

    @Synchronized
    fun close() = runCatching { writer.close() }

    /**
     * Le moteur a tourné pendant l'enregistrement, puis il est coupé depuis [ENGINE_OFF_MS]. Un
     * enregistrement commencé moteur arrêté (essai contact mis) ne s'arrête pas tout seul.
     */
    private fun engineStopped(rpm: Int?, at: Long): Boolean {
        when {
            rpm == null -> Unit
            rpm > 0 -> {
                engineSeen = true
                offSince = null
            }
            engineSeen && offSince == null -> offSince = at
        }
        return offSince?.let { at - it >= ENGINE_OFF_MS } ?: false
    }

    private companion object {
        const val ENGINE_OFF_MS = 60_000L
    }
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

    /** Nouveau fichier avec ses colonnes : habituelles que la voiture remplit, puis valeurs en plus. */
    fun start(context: Context, at: Long, layout: RunColumns = RunColumns()): RecordingRun {
        val stamp = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).format(name)
        val file = File(dir(context), "obd-$stamp.csv")
        val writer = file.bufferedWriter()
        try {
            writer.write(RecordingCsv.header(layout.columns, layout.extras))
            writer.write("\n")
        } catch (error: IOException) {
            writer.close()
            throw error
        }
        trim(context)
        return RecordingRun(file, writer, at, layout)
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
