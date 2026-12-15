package com.fasosoft.vera.mobile.data

import android.content.Context
import android.util.AtomicFile
import androidx.annotation.VisibleForTesting
import androidx.core.content.edit
import com.fasosoft.vera.core.sync.PhoneCopy
import com.fasosoft.vera.core.sync.SyncSections
import com.fasosoft.vera.mobile.widget.Widgets
import java.io.File
import java.io.IOException

/**
 * La copie des données de Vera sur le téléphone (protocole 3) : gardée dans un fichier privé de
 * l'appli, chiffré depuis 0.15 ([CopyCipher]), lisible hors ligne. Vera fait foi : la copie n'est
 * remplacée que par une synchronisation. [syncedAt] est l'heure du téléphone de la dernière synchronisation réussie.
 */
internal object CopyStore {
    private const val FILE = "copie_vera.json"
    private const val PREFS = "vera_mobile_copie"
    private const val SYNCED = "synchronise"

    @Volatile
    private var cached: PhoneCopy? = null

    fun copy(context: Context): PhoneCopy = cached ?: PhoneCopy.load(read(context)).also { cached = it }

    /** Une copie toute neuve tirée du fichier, pour une synchronisation hors du fil principal. */
    fun working(context: Context): PhoneCopy = PhoneCopy.load(read(context))

    fun hasData(context: Context): Boolean = copy(context).let { copy ->
        SyncSections.ALL.any { copy.items(it).isNotEmpty() }
    }

    fun syncedAt(context: Context): Long? = prefs(context).getLong(SYNCED, 0L).takeIf { it > 0 }

    /** Après une synchronisation réussie (hors du fil principal) : écrit puis remplace la copie. */
    fun replace(context: Context, copy: PhoneCopy, at: Long) {
        val file = AtomicFile(File(context.filesDir, FILE))
        val out = file.startWrite()
        try {
            out.write(CopyCipher.seal(context, copy.save().toByteArray(Charsets.UTF_8)))
            file.finishWrite(out)
        } catch (error: IOException) {
            file.failWrite(out)
            throw error
        }
        prefs(context).edit { putLong(SYNCED, at) }
        cached = copy
        Widgets.refresh(context)
    }

    /** Vera oubliée : la copie part avec elle. */
    fun clear(context: Context) {
        AtomicFile(File(context.filesDir, FILE)).delete()
        prefs(context).edit { clear() }
        CopyCipher.clear(context)
        cached = null
        Widgets.refresh(context)
    }

    @VisibleForTesting
    fun use(copy: PhoneCopy?, at: Long? = null, context: Context? = null) {
        cached = copy
        if (context != null && at != null) prefs(context).edit { putLong(SYNCED, at) }
    }

    private fun read(context: Context): String? = runCatching {
        CopyCipher.open(context, AtomicFile(File(context.filesDir, FILE)).readFully())?.let {
            String(it, Charsets.UTF_8)
        }
    }.getOrNull()

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
