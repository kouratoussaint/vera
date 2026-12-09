package com.fasosoft.vera.launcher

import android.content.Context
import androidx.core.content.edit
import com.fasosoft.vera.feature.launcher.LauncherConfig
import com.fasosoft.vera.feature.launcher.UsageBook

/** Réglages du lanceur et carnet des applis ouvertes, gardés sur l'autoradio seulement. */
class LauncherStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var config: LauncherConfig
        get() = LauncherConfig.decode(prefs.getString(KEY_CONFIG, null))
        set(value) = prefs.edit { putString(KEY_CONFIG, value.encode()) }

    val usage: UsageBook
        get() = UsageBook.decode(prefs.getString(KEY_USAGE, null), System.currentTimeMillis()).also { book ->
            if (!prefs.contains(KEY_USAGE)) prefs.edit { putString(KEY_USAGE, book.encode()) }
        }

    fun opened(key: String) {
        prefs.edit { putString(KEY_USAGE, usage.opened(key, System.currentTimeMillis()).encode()) }
    }

    fun update(change: (LauncherConfig) -> LauncherConfig) {
        config = change(config)
    }

    private companion object {
        const val FILE = "vera_launcher"
        const val KEY_CONFIG = "config"
        const val KEY_USAGE = "usage"
    }
}
