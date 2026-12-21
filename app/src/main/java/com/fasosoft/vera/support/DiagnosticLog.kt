package com.fasosoft.vera.support

import android.content.Context
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.DiagnosticEntry
import com.fasosoft.vera.core.support.DiagnosticFormat
import com.fasosoft.vera.core.support.Level
import com.fasosoft.vera.core.support.LogLimits
import java.io.File
import java.io.IOException
import java.time.Instant
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Journal de diagnostic (F32), gardé sur l'appareil dans `diagnostic.log`.
 *
 * Écrit les événements utiles au dépannage (voix, micro, GPS, OBD, plantages) sans jamais garder
 * de position, d'enregistrement audio ni de donnée personnelle. Les écritures passent par un fil
 * à part ; seul un plantage est écrit tout de suite, avant que l'appli s'arrête.
 */
object DiagnosticLog {
    private val writer = Executors.newSingleThreadExecutor { Thread(it, "vera-journal").apply { isDaemon = true } }
    private val state = MutableStateFlow<List<DiagnosticEntry>>(emptyList())
    private var file: File? = null

    /** Lignes présentes dans le fichier ; lu et écrit seulement par le fil d'écriture. */
    private var fileEntries = 0

    /** Lignes du journal, de la plus ancienne à la plus récente. */
    val entries: StateFlow<List<DiagnosticEntry>> = state.asStateFlow()

    fun init(context: Context) {
        if (file != null) return
        val target = File(context.filesDir, FILE_NAME)
        file = target
        writer.execute {
            val loaded = try {
                if (target.exists()) DiagnosticFormat.parse(target.readText()) else emptyList()
            } catch (_: IOException) {
                emptyList()
            }
            fileEntries = loaded.size
            synchronized(this) { state.value = LogLimits.trimmed(LogLimits.trimmed(loaded) + state.value) }
        }
        catchCrashes(context.applicationContext)
        // v0.40 : démarrages et plantages comptés pour mesurer la stabilité
        StabilityRecord.processStarted(context)
    }

    fun info(area: Area, message: String) = add(Level.INFO, area, message)

    fun warn(area: Area, message: String) = add(Level.WARN, area, message)

    fun error(area: Area, message: String, error: Throwable? = null) = add(
        Level.ERROR,
        area,
        error?.let {
            "$message : ${it.javaClass.simpleName} ${it.message.orEmpty()}"
        } ?: message,
    )

    fun clear() {
        synchronized(this) { state.value = emptyList() }
        writer.execute { write(null, rewrite = true) }
    }

    private fun add(level: Level, area: Area, message: String) {
        val entry = DiagnosticEntry(Instant.now(), level, area, message)
        synchronized(this) { state.value = LogLimits.trimmed(state.value + entry) }
        writer.execute { write(entry, rewrite = false) }
    }

    private fun write(entry: DiagnosticEntry?, rewrite: Boolean) {
        val target = file ?: return
        try {
            // Le fichier repart des lignes gardées en mémoire quand il devient trop long
            if (rewrite || fileEntries + 1 >= LogLimits.REWRITE_AT) {
                val kept = state.value
                target.writeText(kept.joinToString("") { DiagnosticFormat.format(it) + "\n" })
                fileEntries = kept.size
            } else if (entry != null) {
                target.appendText(DiagnosticFormat.format(entry) + "\n")
                fileEntries++
            }
        } catch (_: IOException) {
            // Mémoire pleine : le journal n'est pas indispensable au fonctionnement
        }
    }

    /** Un plantage est écrit tout de suite, pile d'appels comprise, puis Android prend la main. */
    private fun catchCrashes(context: Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            val entry =
                DiagnosticEntry(
                    Instant.now(),
                    Level.ERROR,
                    Area.APP,
                    "${LogLimits.CRASH_PREFIX} (${thread.name}) : ${error.stackTraceToString()}",
                )
            try {
                file?.appendText(DiagnosticFormat.format(entry) + "\n")
            } catch (_: IOException) {
                // Rien de plus à faire : Android va arrêter l'appli
            }
            runCatching { StabilityRecord.crash(context) }
            previous?.uncaughtException(thread, error)
        }
    }

    private const val FILE_NAME = "diagnostic.log"
}
