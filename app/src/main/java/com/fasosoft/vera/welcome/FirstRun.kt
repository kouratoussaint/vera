package com.fasosoft.vera.welcome

import android.content.Intent
import com.fasosoft.vera.BuildConfig
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.support.NewsFile
import com.fasosoft.vera.support.WhatsNewActivity
import com.fasosoft.vera.ui.VeraActivity

/**
 * À l'ouverture de l'accueil (v0.45) : le démarrage guidé la première fois, sinon « Quoi de neuf »
 * une fois après une mise à jour. Vrai si l'un des deux s'ouvre : l'accueil attend alors pour
 * demander ses autorisations.
 */
internal object FirstRun {
    fun open(activity: VeraActivity, preferences: VeraPreferences): Boolean {
        if (!preferences.welcomeDone) {
            activity.startActivity(Intent(activity, WelcomeActivity::class.java))
            return true
        }
        val seen = preferences.lastSeenVersion
        val unseen = NewsFile.unseen(activity, preferences)
        preferences.lastSeenVersion = BuildConfig.VERSION_NAME
        if (unseen.isNotEmpty()) {
            activity.startActivity(WhatsNewActivity.intent(activity, seen ?: NewsFile.FIRST_TRACKED))
        }
        return unseen.isNotEmpty()
    }
}
