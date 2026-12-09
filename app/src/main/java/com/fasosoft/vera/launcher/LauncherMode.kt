package com.fasosoft.vera.launcher

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings

/**
 * Vera comme écran d'accueil de l'autoradio (ADR 0014). L'entrée HOME est un alias désactivé par
 * défaut : tant que le conducteur ne l'active pas, rien ne change pour son lanceur. Le désactiver
 * rend la main au lanceur d'origine.
 */
object LauncherMode {
    private const val ALIAS = "com.fasosoft.vera.launcher.HomeAlias"

    fun enabled(context: Context): Boolean = context.packageManager.getComponentEnabledSetting(alias(context)) ==
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    /** Vrai si Android ouvre Vera quand on appuie sur Accueil. */
    fun isDefault(context: Context): Boolean =
        context.packageManager.resolveActivity(home(), PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName == context.packageName

    /** Active l'entrée HOME puis demande à Android de choisir Vera comme écran d'accueil. */
    fun enable(activity: Activity) {
        set(activity, PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
        chooseHome(activity)
    }

    /** Revenir au lanceur d'origine : l'entrée HOME disparaît et Android rouvre l'autre lanceur. */
    fun disable(activity: Activity) {
        set(activity, PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
        activity.startActivity(home().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Réglage « Appli d'accueil » d'Android s'il existe, sinon le choix proposé par l'appui sur Accueil. */
    fun chooseHome(activity: Activity) {
        try {
            activity.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            activity.startActivity(home().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun set(context: Context, state: Int) {
        context.packageManager.setComponentEnabledSetting(alias(context), state, PackageManager.DONT_KILL_APP)
    }

    private fun alias(context: Context) = ComponentName(context, ALIAS)

    private fun home() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
}
