package com.fasosoft.vera.launcher

import android.app.Activity
import android.app.AlertDialog
import android.widget.Toast
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.launcher.AppEntry
import com.fasosoft.vera.feature.launcher.LauncherConfig
import com.fasosoft.vera.feature.launcher.LauncherStyle
import com.fasosoft.vera.feature.launcher.ShortcutTarget
import com.fasosoft.vera.feature.launcher.normalize

/** Choix de l'appli d'un raccourci : automatique (défaut du thème) ou une appli de la liste. */
class ShortcutPicker(
    private val activity: Activity,
    private val targets: LauncherTargets,
    private val store: LauncherStore,
    private val style: LauncherStyle,
) {
    /** Raccourci [index] (0 à 6) : la liste des applis, la sorte automatique en tête. */
    fun pick(index: Int, onDone: () -> Unit) {
        val apps = sortedApps()
        val auto = style.defaults[index]
        val labels = listOf(activity.getString(R.string.launcher_pick_auto, activity.getString(targets.label(auto)))) +
            apps.map { it.label }
        AlertDialog.Builder(activity)
            .setTitle(activity.getString(R.string.launcher_slot_shortcut, index + 1))
            .setItems(labels.toTypedArray()) { _, which ->
                val target = if (which ==
                    0
                ) {
                    null
                } else {
                    apps[which - 1].let { ShortcutTarget.App(it.packageName, it.activity, it.label) }
                }
                store.update { it.withSlot(index, target) }
                onDone()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /** Appui long dans « Toutes les applis » : mettre [app] dans l'un des sept raccourcis. */
    fun pin(app: AppEntry, onDone: () -> Unit) {
        val current = store.config.shortcuts(style)
        val labels = (0 until LauncherConfig.SETTABLE).map { index ->
            activity.getString(R.string.launcher_pin_slot, index + 1, targets.button(current[index]).label)
        }
        AlertDialog.Builder(activity)
            .setTitle(activity.getString(R.string.launcher_pin_title, app.label))
            .setItems(labels.toTypedArray()) { _, index ->
                store.update { it.withSlot(index, ShortcutTarget.App(app.packageName, app.activity, app.label)) }
                Toast.makeText(
                    activity,
                    activity.getString(R.string.launcher_pinned, app.label, index + 1),
                    Toast.LENGTH_SHORT,
                )
                    .show()
                onDone()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun sortedApps(): List<AppEntry> =
        targets.apps.filter { it.packageName != activity.packageName }.sortedBy { normalize(it.label) }
}
