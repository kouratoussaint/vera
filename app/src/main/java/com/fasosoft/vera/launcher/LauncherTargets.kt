package com.fasosoft.vera.launcher

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.launcher.AppEntry
import com.fasosoft.vera.feature.launcher.ShortcutKind
import com.fasosoft.vera.feature.launcher.ShortcutResolver
import com.fasosoft.vera.feature.launcher.ShortcutTarget
import com.fasosoft.vera.obd.EngineActivity
import com.fasosoft.vera.vehicle.VehicleHealthActivity

/** Un raccourci prêt à dessiner : nom, icône de la maquette (ou de l'appli), famille de couleur. */
data class ShortcutButton(
    val label: String,
    /** Nom court pour la barre de Carbone (« Radio »), sinon le même. */
    val shortLabel: String,
    @DrawableRes val icon: Int,
    val appIcon: Drawable?,
    /** 1 musique, 2 radio, 3 navigation et téléphone, 4 autres ; 0 pour « Toutes ». */
    val group: Int,
    /** Aucune appli trouvée sur l'autoradio : le raccourci propose d'en choisir une. */
    val missing: Boolean,
)

/**
 * Relie les raccourcis du lanceur aux applis de l'autoradio et aux écrans de Vera, et les ouvre.
 * La liste des applis est relue quand une appli est installée ou retirée.
 */
class LauncherTargets(private val context: Context, private val installed: InstalledApps) {
    private val store = LauncherStore(context)
    private val own = context.packageName

    var apps: List<AppEntry> = emptyList()

    fun reload() {
        apps = installed.load()
    }

    /** L'appli qu'ouvre un raccourci, ou null (écran de Vera, ou appli introuvable). */
    fun app(target: ShortcutTarget): AppEntry? = when (target) {
        is ShortcutTarget.Auto -> ShortcutResolver.resolve(target.kind, apps, own)
        is ShortcutTarget.App -> apps.firstOrNull { it.key == target.key }
    }

    fun button(target: ShortcutTarget): ShortcutButton = when (target) {
        is ShortcutTarget.Auto -> {
            val kind = target.kind
            val label = context.getString(label(kind))
            val short = if (kind == ShortcutKind.RADIO) context.getString(R.string.shortcut_radio_short) else label
            ShortcutButton(label, short, icon(kind), null, group(kind), missing = !kind.isVera && app(target) == null)
        }
        is ShortcutTarget.App -> {
            val app = app(target)
            val kind = app?.let(ShortcutResolver::kindOf)
            val label = app?.label ?: target.label
            ShortcutButton(
                label = label,
                shortLabel = label,
                icon = kind?.let(::icon) ?: R.drawable.ic_m_grid,
                appIcon = if (kind == null && app != null) installed.icon(app) else null,
                group = kind?.let(::group) ?: OTHER,
                missing = app == null,
            )
        }
    }

    /** Ouvre le raccourci ; faux si aucune appli ne correspond (il faut alors en choisir une). */
    fun open(activity: Activity, target: ShortcutTarget): Boolean {
        if (target is ShortcutTarget.Auto && target.kind.isVera) {
            activity.startActivity(Intent(activity, screen(target.kind)))
            return true
        }
        return app(target)?.let { open(activity, it) } ?: false
    }

    fun open(activity: Activity, app: AppEntry): Boolean {
        val opened = installed.open(activity, app)
        if (opened) store.opened(app.key)
        return opened
    }

    fun icon(app: AppEntry): Drawable? = installed.icon(app)

    @StringRes
    fun label(kind: ShortcutKind): Int = when (kind) {
        ShortcutKind.MUSIC -> R.string.shortcut_music
        ShortcutKind.RADIO -> R.string.shortcut_radio
        ShortcutKind.NAVIGATION -> R.string.shortcut_navigation
        ShortcutKind.PHONE -> R.string.shortcut_phone
        ShortcutKind.VIDEO -> R.string.shortcut_video
        ShortcutKind.MIRROR -> R.string.shortcut_mirror
        ShortcutKind.SETTINGS -> R.string.shortcut_settings
        ShortcutKind.VEHICLE -> R.string.shortcut_vehicle
        ShortcutKind.DIAGNOSTIC -> R.string.shortcut_diagnostic
        ShortcutKind.ALL -> R.string.shortcut_all
    }

    private fun screen(kind: ShortcutKind): Class<out Activity> = when (kind) {
        ShortcutKind.VEHICLE -> VehicleHealthActivity::class.java
        ShortcutKind.DIAGNOSTIC -> EngineActivity::class.java
        else -> LauncherAppsActivity::class.java
    }

    companion object {
        private const val ALL = 0
        private const val MUSIC = 1
        private const val RADIO = 2
        private const val ROAD = 3
        private const val OTHER = 4

        @DrawableRes
        fun icon(kind: ShortcutKind): Int = when (kind) {
            ShortcutKind.MUSIC -> R.drawable.ic_m_music
            ShortcutKind.RADIO -> R.drawable.ic_m_radio
            ShortcutKind.NAVIGATION -> R.drawable.ic_m_navigation
            ShortcutKind.PHONE -> R.drawable.ic_m_phone
            ShortcutKind.VIDEO -> R.drawable.ic_m_video
            ShortcutKind.MIRROR -> R.drawable.ic_m_cast
            ShortcutKind.SETTINGS -> R.drawable.ic_m_sliders
            ShortcutKind.VEHICLE -> R.drawable.ic_m_vehicle
            ShortcutKind.DIAGNOSTIC -> R.drawable.ic_m_activity
            ShortcutKind.ALL -> R.drawable.ic_m_grid
        }

        fun group(kind: ShortcutKind): Int = when (kind) {
            ShortcutKind.MUSIC -> MUSIC
            ShortcutKind.RADIO -> RADIO
            ShortcutKind.NAVIGATION, ShortcutKind.PHONE -> ROAD
            ShortcutKind.ALL -> ALL
            else -> OTHER
        }
    }
}
