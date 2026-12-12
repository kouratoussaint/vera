package com.fasosoft.vera.support

import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.fasosoft.vera.BuildConfig
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.News
import com.fasosoft.vera.core.support.Release
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.ActivityReadingBinding
import com.fasosoft.vera.ui.Reading
import com.fasosoft.vera.ui.VeraActivity

/** v0.45 : nouveautés de l'appli, lues dans `assets/nouveautes.txt`. */
object NewsFile {
    private const val FILE = "nouveautes.txt"

    fun load(context: Context): List<Release> = runCatching {
        context.assets.open(FILE).bufferedReader().use { News.parse(it.readText()) }
    }.getOrDefault(emptyList())

    /** Nouveautés de la version installée. */
    fun current(context: Context): Release? = News.of(load(context), BuildConfig.VERSION_NAME)

    /**
     * Après une mise à jour : les versions pas encore présentées. Qui avait Vera avant la v0.45
     * (aucune version notée) voit les nouveautés depuis la 0.44.
     */
    fun unseen(context: Context, preferences: VeraPreferences): List<Release> {
        val seen = preferences.lastSeenVersion ?: FIRST_TRACKED.takeIf { preferences.welcomeDone }
        return News.since(load(context), seen, BuildConfig.VERSION_NAME)
    }

    /** Dernière version sans « Quoi de neuf » : ses utilisateurs voient les nouveautés suivantes. */
    const val FIRST_TRACKED = "0.44.0"
}

/**
 * « Quoi de neuf » (v0.45) : ouvert une fois après une mise à jour, et depuis Réglages › À
 * propos et l'écran Mise à jour (les cinq dernières versions).
 */
class WhatsNewActivity : VeraActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityReadingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val reading = Reading(this, binding)
        reading.title(R.string.whats_new_title)
        reading.action(R.string.whats_new_ok) { finish() }
        val releases = NewsFile.load(this)
        val shown = intent.getStringExtra(EXTRA_SINCE)
            ?.let { News.since(releases, it, BuildConfig.VERSION_NAME) }
            ?.takeIf { it.isNotEmpty() }
            ?: releases.take(SHOWN)
        reading.paragraph(getString(R.string.whats_new_installed, BuildConfig.VERSION_NAME))
        shown.forEach { release ->
            reading.section(getString(R.string.whats_new_version, release.version, release.title))
            release.items.forEach { reading.paragraph("•  $it") }
        }
        VeraPreferences(this).lastSeenVersion = BuildConfig.VERSION_NAME
    }

    companion object {
        private const val EXTRA_SINCE = "since"
        private const val SHOWN = 5

        fun intent(context: Context, since: String? = null): Intent =
            Intent(context, WhatsNewActivity::class.java).putExtra(EXTRA_SINCE, since)
    }
}
