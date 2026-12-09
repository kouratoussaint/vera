package com.fasosoft.vera.launcher

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.Settings
import com.fasosoft.vera.feature.launcher.AppCategory
import com.fasosoft.vera.feature.launcher.AppEntry
import com.fasosoft.vera.feature.launcher.Role

/**
 * Applis installées sur l'autoradio, lues par Android (lanceur, ADR 0014). Rien n'est envoyé :
 * la liste sert à l'écran « Toutes les applis » et aux raccourcis.
 */
class InstalledApps(context: Context) {
    private val pm: PackageManager = context.packageManager
    private val icons = mutableMapOf<String, Drawable?>()

    /** Applis qu'on peut ouvrir (action MAIN, catégorie LAUNCHER), avec leur catégorie et leurs rôles. */
    fun load(): List<AppEntry> {
        val roles = roles()
        return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { info ->
                val app = info.activityInfo
                AppEntry(
                    packageName = app.packageName,
                    activity = app.name,
                    label = info.loadLabel(pm).toString(),
                    category = category(app.applicationInfo),
                    roles = roles.filterValues { app.packageName in it }.keys,
                )
            }
            .distinctBy { it.key }
    }

    fun icon(app: AppEntry): Drawable? = icons.getOrPut(app.key) {
        runCatching { pm.getActivityIcon(ComponentName(app.packageName, app.activity)) }.getOrNull()
    }

    /** Ouvre l'appli ; faux si elle a disparu entre-temps. */
    fun open(context: Context, app: AppEntry): Boolean = try {
        context.startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(ComponentName(app.packageName, app.activity))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
        )
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    /** Paquets qui remplissent chaque rôle standard d'Android. */
    private fun roles(): Map<Role, Set<String>> = mapOf(
        Role.MUSIC to handlers(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)),
        Role.MAPS to handlers(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=0,0"))) +
            handlers(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MAPS)),
        Role.DIALER to handlers(Intent(Intent.ACTION_DIAL)),
        Role.SETTINGS to handlers(Intent(Settings.ACTION_SETTINGS)),
        Role.BROWSER to handlers(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)),
        Role.GALLERY to handlers(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY)),
    )

    private fun handlers(intent: Intent): Set<String> =
        pm.queryIntentActivities(intent, 0).map { it.activityInfo.packageName }.toSet()

    private fun category(info: ApplicationInfo): AppCategory = when (info.category) {
        ApplicationInfo.CATEGORY_AUDIO -> AppCategory.AUDIO
        ApplicationInfo.CATEGORY_VIDEO -> AppCategory.VIDEO
        ApplicationInfo.CATEGORY_IMAGE -> AppCategory.IMAGE
        ApplicationInfo.CATEGORY_MAPS -> AppCategory.MAPS
        ApplicationInfo.CATEGORY_SOCIAL -> AppCategory.SOCIAL
        ApplicationInfo.CATEGORY_NEWS -> AppCategory.NEWS
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> AppCategory.PRODUCTIVITY
        ApplicationInfo.CATEGORY_GAME -> AppCategory.GAME
        else -> AppCategory.UNDEFINED
    }
}
